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
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                errors.add("DB_URL must contain a valid database host");
                return;
            }
            if (isLoopbackOrWildcardHost(host)) {
                errors.add("DB_URL must not point to a loopback or wildcard host");
            }
        } catch (IllegalArgumentException exception) {
            errors.add("DB_URL must be a valid PostgreSQL JDBC URL");
        }
    }


    private static boolean isLoopbackOrWildcardHost(String host) {
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost")) {
            return true;
        }

        // Parse only numeric address literals. Never resolve a database hostname during startup.
        String address = normalizedHost;
        if (address.startsWith("[") && address.endsWith("]")) {
            address = address.substring(1, address.length() - 1);
        }
        boolean ipv4Literal = address.matches("\\d{1,3}(\\.\\d{1,3}){3}");
        if (!ipv4Literal && !address.contains(":")) {
            return false;
        }
        try {
            InetAddress parsed = InetAddress.getByName(address);
            return parsed.isLoopbackAddress() || parsed.isAnyLocalAddress();
        } catch (UnknownHostException exception) {
            // An invalid numeric literal is rejected by URI/driver validation, not DNS lookup.
            return false;
        }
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
