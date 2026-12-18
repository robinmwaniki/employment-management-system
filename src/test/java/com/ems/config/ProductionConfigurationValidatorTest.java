package com.ems.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class ProductionConfigurationValidatorTest {

    private static final String VALID_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void acceptsCompleteSafeProductionConfiguration() {
        Map<String, String> properties = validProperties();

        assertDoesNotThrow(() -> ProductionConfigurationValidator.validate(properties::get));
    }

    @Test
    void rejectsMissingRequiredSecretsWithoutEchoingValues() {
        Map<String, String> properties = validProperties();
        properties.remove("JWT_SECRET");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));

        assertTrue(exception.getMessage().contains("JWT_SECRET is required"));
        assertTrue(!exception.getMessage().contains(VALID_SECRET));
    }

    @Test
    void rejectsWeakOrMalformedJwtSecret() {
        Map<String, String> properties = validProperties();
        properties.put("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[16]));

        assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));

        properties.put("JWT_SECRET", "not-base64");
        assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
    }

    @Test
    void rejectsLocalDatabaseAndNonHttpsCorsOrigin() {
        Map<String, String> properties = validProperties();
        properties.put("DB_URL", "jdbc:postgresql://localhost:5432/ems");
        properties.put("CORS_ALLOWED_ORIGIN", "http://localhost:5173");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));

        assertTrue(exception.getMessage().contains("DB_URL"));
        assertTrue(exception.getMessage().contains("CORS_ALLOWED_ORIGIN"));
    }

    @Test
    void rejectsDevelopmentSigningKeyAndCorsPath() {
        Map<String, String> properties = validProperties();
        properties.put("JWT_SECRET", "ZGV2LW9ubHktand0LWtleS1kby1ub3QtdXNlLWluLXByb2R1Y3Rpb24tMDEyMzQ1Njc4OQ==");
        assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));

        properties.put("JWT_SECRET", VALID_SECRET);
        properties.put("CORS_ALLOWED_ORIGIN", "https://ems.example.com/untrusted-path");
        assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
    }

    @Test
    void rejectsSwaggerWhenExplicitlyEnabled() {
        Map<String, String> properties = validProperties();
        properties.put("SWAGGER_ENABLED", "true");

        assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
    }

    @Test
    void rejectsS3StorageWithoutBucketAndInsecureEndpoint() {
        Map<String, String> properties = validProperties();
        properties.put("EMS_STORAGE_PROVIDER", "s3");
        properties.put("EMS_STORAGE_S3_ENDPOINT", "http://objects.example.com");
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
        assertTrue(exception.getMessage().contains("EMS_STORAGE_S3_BUCKET"));
        assertTrue(exception.getMessage().contains("EMS_STORAGE_S3_ENDPOINT"));
    }

    @Test
    void acceptsS3StorageWithBucketAndHttpsEndpoint() {
        Map<String, String> properties = validProperties();
        properties.put("EMS_STORAGE_PROVIDER", "s3");
        properties.put("EMS_STORAGE_S3_BUCKET", "ems-private-files");
        properties.put("EMS_STORAGE_S3_ENDPOINT", "https://objects.example.com");
        assertDoesNotThrow(() -> ProductionConfigurationValidator.validate(properties::get));
    }

    @Test
    void requiresAbsoluteLocalStoragePathInProduction() {
        Map<String, String> properties = validProperties();
        properties.put("EMS_STORAGE_PROVIDER", "local");
        properties.put("EMS_STORAGE_LOCAL_DIRECTORY", "./uploads");
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
        assertTrue(exception.getMessage().contains("EMS_STORAGE_LOCAL_DIRECTORY"));
    }


    @Test
    void rejectsAllLoopbackAndWildcardDatabaseAddressForms() {
        for (String host : new String[] {
                "127.0.0.1", "127.0.0.2", "2130706433", "0177.0.0.1",
                "0.0.0.0", "[::1]", "[::]", "[::ffff:127.0.0.1]", "[::127.0.0.1]"
        }) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://" + host + ":5432/ems?sslmode=require");

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> ProductionConfigurationValidator.validate(properties::get),
                    "Expected unsafe database host to be rejected: " + host);

            assertTrue(exception.getMessage().contains(
                    "DB_URL must not point to a loopback or wildcard host"));
        }
    }


    @Test
    void rejectsNonstandardIpv4AuthorityFormsAsInvalidDatabaseHosts() {
        for (String host : new String[] {"127.1", "127.0.1", "0x7f.0.0.1"}) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://" + host + ":5432/ems?sslmode=require");

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> ProductionConfigurationValidator.validate(properties::get),
                    "Expected nonstandard IPv4 host to be rejected: " + host);

            assertTrue(exception.getMessage().contains(
                    "DB_URL must contain a valid database host"),
                    "Unexpected validation message for host " + host + ": "
                            + exception.getMessage());
        }
    }

    @Test
    void rejectsLocalhostSubdomainsAndTrailingDotFormsWithoutResolvingDns() {
        for (String host : new String[] {
                "localhost.", "database.localhost", "database.localhost."
        }) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://" + host + ":5432/ems");

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> ProductionConfigurationValidator.validate(properties::get));

            assertTrue(exception.getMessage().contains(
                    "DB_URL must not point to a loopback or wildcard host"));
        }
    }


    @Test
    void allowsNonLoopbackPrivateDatabaseAddressLiterals() {
        for (String host : new String[] {"10.0.0.2", "192.168.1.20", "[fd00::2]"}) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://" + host + ":5432/ems?sslmode=require");

            assertDoesNotThrow(() ->
                    ProductionConfigurationValidator.validate(properties::get),
                    "Expected non-loopback database host to be accepted: " + host);
        }
    }

    @Test
    void rejectsPostgresUrlsWithoutExplicitTlsOrWithDowngradeModes() {
        for (String suffix : new String[] {
                "", "?sslmode=prefer", "?sslmode=allow", "?sslmode=disable", "?sslmode=unknown"
        }) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://db.example.com:5432/ems" + suffix);

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> ProductionConfigurationValidator.validate(properties::get));
            assertTrue(exception.getMessage().contains("DB_URL"));
        }
    }

    @Test
    void acceptsExplicitPostgresTlsModes() {
        for (String mode : new String[] {"require", "verify-ca", "verify-full"}) {
            Map<String, String> properties = validProperties();
            properties.put("DB_URL", "jdbc:postgresql://db.example.com:5432/ems?sslmode=" + mode);
            assertDoesNotThrow(() -> ProductionConfigurationValidator.validate(properties::get));
        }
    }

    @Test
    void rejectsDuplicateSslModeAndCredentialsEmbeddedInDatabaseUrl() {
        Map<String, String> properties = validProperties();
        properties.put("DB_URL",
                "jdbc:postgresql://db.example.com:5432/ems?sslmode=require&sslmode=disable");
        IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
        assertTrue(duplicate.getMessage().contains("sslmode only once"));

        properties.put("DB_URL",
                "jdbc:postgresql://inline-user:inline-password@db.example.com:5432/ems?sslmode=require");
        IllegalStateException credentials = assertThrows(IllegalStateException.class,
                () -> ProductionConfigurationValidator.validate(properties::get));
        assertTrue(credentials.getMessage().contains("must not embed database credentials"));
        assertTrue(!credentials.getMessage().contains("inline-password"));
    }

    private static Map<String, String> validProperties() {
        Map<String, String> properties = new HashMap<>();
        properties.put("DB_URL", "jdbc:postgresql://db.example.com:5432/ems?sslmode=require");
        properties.put("DB_USERNAME", "ems_app");
        properties.put("DB_PASSWORD", "managed-secret");
        properties.put("JWT_SECRET", VALID_SECRET);
        properties.put("CORS_ALLOWED_ORIGIN", "https://ems.example.com");
        properties.put("SWAGGER_ENABLED", "false");
        return properties;
    }
}
