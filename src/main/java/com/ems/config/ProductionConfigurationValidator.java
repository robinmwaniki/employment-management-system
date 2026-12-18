package com.ems.config;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast when the production profile is configured with unsafe defaults.
 * Validation reports property names only and never logs supplied secret values.
 */
@Component
@Profile("prod")
public class ProductionConfigurationValidator implements ApplicationRunner {

    private final Environment environment;

    public ProductionConfigurationValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        validate(environment::getProperty);
    }

    static void validate(Function<String, String> property) {
        List<String> errors = new ArrayList<>();

        String databaseUrl = required(property, "DB_URL", errors);
        String databaseUsername = required(property, "DB_USERNAME", errors);
        required(property, "DB_PASSWORD", errors);
        String jwtSecret = required(property, "JWT_SECRET", errors);
        String corsOrigin = required(property, "CORS_ALLOWED_ORIGIN", errors);

        if (databaseUsername != null && databaseUsername.isBlank()) {
            errors.add("DB_USERNAME must not be blank");
        }
        validateDatabaseUrl(databaseUrl, errors);
        validateJwtSecret(jwtSecret, errors);
        validateCorsOrigin(corsOrigin, errors);
        validateStorageConfiguration(property, errors);

        String swaggerEnabled = property.apply("SWAGGER_ENABLED");
        if (swaggerEnabled != null && Boolean.parseBoolean(swaggerEnabled)) {
            errors.add("SWAGGER_ENABLED must be false in the prod profile");
        }

        if (!errors.isEmpty()) {
            throw new IllegalStateException(
                    "Unsafe production configuration: " + String.join("; ", errors));
        }
    }

    private static void validateStorageConfiguration(
            Function<String, String> property, List<String> errors) {
        String provider = property.apply("EMS_STORAGE_PROVIDER");
        if (provider == null || provider.isBlank()) return;
        String normalized = provider.trim().toLowerCase(Locale.ROOT);
        if (!List.of("database", "local", "s3").contains(normalized)) {
            errors.add("EMS_STORAGE_PROVIDER must be database, local, or s3");
            return;
        }
        if (normalized.equals("s3")) {
            String bucket = property.apply("EMS_STORAGE_S3_BUCKET");
            if (bucket == null || bucket.isBlank())
                errors.add("EMS_STORAGE_S3_BUCKET is required when S3 storage is selected");
            String endpoint = property.apply("EMS_STORAGE_S3_ENDPOINT");
            if (endpoint != null && !endpoint.isBlank()) {
                try {
                    URI uri = URI.create(endpoint);
                    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null)
                        errors.add("EMS_STORAGE_S3_ENDPOINT must be an HTTPS endpoint in production");
                } catch (IllegalArgumentException exception) {
                    errors.add("EMS_STORAGE_S3_ENDPOINT must be a valid HTTPS URL");
                }
            }
        }
        if (normalized.equals("local")) {
            String directory = property.apply("EMS_STORAGE_LOCAL_DIRECTORY");
            if (directory == null || directory.isBlank() || !java.nio.file.Path.of(directory).isAbsolute())
                errors.add("EMS_STORAGE_LOCAL_DIRECTORY must be an absolute persistent-volume path in production");
        }
    }

    private static String required(Function<String, String> property, String name, List<String> errors) {
        String value = property.apply(name);
        if (value == null || value.isBlank()) {
            errors.add(name + " is required");
            return null;
        }
        return value.trim();
    }

    private static void validateDatabaseUrl(String value, List<String> errors) {
        if (value == null) {
            return;
        }
        if (!value.startsWith("jdbc:postgresql://")) {
            errors.add("DB_URL must use the PostgreSQL JDBC scheme");
            return;
        }
        try {
            URI uri = URI.create(value.substring("jdbc:".length()));
            if (uri.getRawUserInfo() != null) {
                errors.add("DB_URL must not embed database credentials; use DB_USERNAME and DB_PASSWORD");
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                errors.add("DB_URL must contain a valid database host");
                return;
            }
            if (isLoopbackOrWildcardHost(host)) {
                errors.add("DB_URL must not point to a loopback or wildcard host");
            }
            validateDatabaseTls(uri, errors);
        } catch (IllegalArgumentException exception) {
            errors.add("DB_URL must be a valid PostgreSQL JDBC URL");
        }
    }


    /**
     * PostgreSQL JDBC defaults to opportunistic TLS. Production must explicitly
     * require encryption so a failed TLS negotiation cannot silently downgrade
     * the database connection to plaintext.
     */
    private static void validateDatabaseTls(URI uri, List<String> errors) {
        String query = uri.getQuery();
        String sslMode = null;
        boolean duplicateSslMode = false;
        if (query != null) {
            for (String parameter : query.split("&")) {
                String[] pair = parameter.split("=", 2);
                if (pair.length == 2 && "sslmode".equalsIgnoreCase(pair[0])) {
                    if (sslMode != null) {
                        duplicateSslMode = true;
                    }
                    sslMode = pair[1].trim().toLowerCase(Locale.ROOT);
                }
            }
        }

        if (duplicateSslMode) {
            errors.add("DB_URL must specify sslmode only once");
        } else if (sslMode == null) {
            errors.add("DB_URL must explicitly set sslmode=require, verify-ca, or verify-full");
        } else if (!List.of("require", "verify-ca", "verify-full").contains(sslMode)) {
            errors.add("DB_URL sslmode must require TLS: use require, verify-ca, or verify-full");
        }
    }

    private static boolean isLoopbackOrWildcardHost(String host) {
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        while (normalizedHost.endsWith(".")) {
            normalizedHost = normalizedHost.substring(0, normalizedHost.length() - 1);
        }
        if (normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost")) {
            return true;
        }

        String address = normalizedHost;
        if (address.startsWith("[") && address.endsWith("]")) {
            address = address.substring(1, address.length() - 1);
        }

        // inet_aton-compatible numeric IPv4 forms include 127.1, integer,
        // octal and hexadecimal representations. Parse them locally so startup
        // never performs DNS resolution for a configured database hostname.
        if (isIpv4LiteralCandidate(address)) {
            Long ipv4 = parseIpv4Literal(address);
            if (ipv4 == null) {
                return true;
            }
            return isLoopbackOrWildcardIpv4(ipv4);
        }

        // A colon guarantees this is an IPv6 literal candidate; strip an optional
        // zone identifier before asking the JDK parser to inspect the address.
        if (address.contains(":")) {
            int zoneIndex = address.indexOf('%');
            String ipv6 = zoneIndex >= 0 ? address.substring(0, zoneIndex) : address;
            try {
                return isLoopbackOrWildcardIpv6(InetAddress.getByName(ipv6).getAddress());
            } catch (UnknownHostException exception) {
                // Reject malformed IPv6 literals instead of treating them as hostnames.
                return true;
            }
        }

        return false;
    }

    private static boolean isIpv4LiteralCandidate(String address) {
        return address.matches("(?i)(?:0x[0-9a-f]+|[0-9]+)(?:\\.(?:0x[0-9a-f]+|[0-9]+)){0,3}");
    }

    private static Long parseIpv4Literal(String address) {
        String[] parts = address.split("\\.", -1);
        if (parts.length < 1 || parts.length > 4) {
            return null;
        }

        long result = 0;
        for (int index = 0; index < parts.length; index++) {
            String part = parts[index];
            int radix = 10;
            if (part.startsWith("0x") || part.startsWith("0X")) {
                radix = 16;
                part = part.substring(2);
            } else if (part.length() > 1 && part.startsWith("0")) {
                radix = 8;
                part = part.substring(1);
            }
            if (part.isEmpty()) {
                return null;
            }

            final long value;
            try {
                value = Long.parseLong(part, radix);
            } catch (NumberFormatException exception) {
                return null;
            }

            boolean lastPart = index == parts.length - 1;
            long maximum = lastPart
                    ? 0xffff_ffffL >>> (8 * (parts.length - 1))
                    : 0xffL;
            if (value < 0 || value > maximum) {
                return null;
            }

            if (lastPart) {
                result |= value;
            } else {
                result |= value << (24 - (8 * index));
            }
        }
        return result;
    }

    private static boolean isLoopbackOrWildcardIpv4(long address) {
        return address == 0L || (address & 0xff00_0000L) == 0x7f00_0000L;
    }

    private static boolean isLoopbackOrWildcardIpv6(byte[] address) {
        if (address.length == 4) {
            long ipv4 = ((address[0] & 0xffL) << 24)
                    | ((address[1] & 0xffL) << 16)
                    | ((address[2] & 0xffL) << 8)
                    | (address[3] & 0xffL);
            return isLoopbackOrWildcardIpv4(ipv4);
        }
        if (address.length != 16) {
            return false;
        }

        boolean allZero = true;
        boolean loopback = address[15] == 1;
        for (int index = 0; index < 16; index++) {
            if (address[index] != 0) {
                allZero = false;
            }
            if (index < 15 && address[index] != 0) {
                loopback = false;
            }
        }
        if (allZero || loopback) {
            return true;
        }

        boolean ipv4Mapped = address[10] == (byte) 0xff && address[11] == (byte) 0xff;
        boolean ipv4Compatible = true;
        for (int index = 0; index < 12; index++) {
            if (address[index] != 0) {
                ipv4Compatible = false;
                break;
            }
        }
        if (ipv4Mapped || ipv4Compatible) {
            long ipv4 = ((address[12] & 0xffL) << 24)
                    | ((address[13] & 0xffL) << 16)
                    | ((address[14] & 0xffL) << 8)
                    | (address[15] & 0xffL);
            return isLoopbackOrWildcardIpv4(ipv4);
        }
        return false;
    }

    private static void validateJwtSecret(String value, List<String> errors) {
        if (value == null) {
            return;
        }
        if (value.equals("ZGV2LW9ubHktand0LWtleS1kby1ub3QtdXNlLWluLXByb2R1Y3Rpb24tMDEyMzQ1Njc4OQ==")) {
            errors.add("JWT_SECRET must not use the development-profile signing key");
            return;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            if (decoded.length < 32) {
                errors.add("JWT_SECRET must decode to at least 32 bytes");
            }
        } catch (IllegalArgumentException exception) {
            errors.add("JWT_SECRET must be valid Base64");
        }
    }

    private static void validateCorsOrigin(String value, List<String> errors) {
        if (value == null) {
            return;
        }
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || (uri.getRawPath() != null && !uri.getRawPath().isEmpty())
                    || "*".equals(value)
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null) {
                errors.add("CORS_ALLOWED_ORIGIN must be one exact HTTPS origin");
            }
        } catch (IllegalArgumentException exception) {
            errors.add("CORS_ALLOWED_ORIGIN must be a valid HTTPS origin");
        }
    }
}
