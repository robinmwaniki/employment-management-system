package com.ems;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the current Liquibase changelog can bootstrap an empty
 * PostgreSQL database, enforce core constraints, and safely run a second time.
 */
class LiquibaseFreshDatabaseIntegrationTests {

    private static PostgreSQLContainer postgres;

    @BeforeAll
    static void startDatabase() {
        postgres = new PostgreSQLContainer("postgres:18-alpine");
        postgres.start();
    }

    @AfterAll
    static void stopDatabase() {
        if (postgres != null) {
            postgres.stop();
        }
    }

    @Test
    void freshDatabaseIsFullyBootstrappedAndLiquibaseUpdateIsIdempotent() throws Exception {
        try (Connection migrationConnection = connection()) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(migrationConnection));
            Liquibase liquibase = new Liquibase(
                    "db/changelog/db.changelog-master.xml",
                    new ClassLoaderResourceAccessor(),
                    database);

            liquibase.update(new Contexts(), new LabelExpression());
            liquibase.update(new Contexts(), new LabelExpression());
        }

        assertThat(query("SELECT count(*) FROM databasechangelog"))
                .isEqualTo("14");
        assertThat(query("""
                SELECT count(DISTINCT table_name) FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND column_name = 'public_id'
                """))
                .isEqualTo("13");

        assertTableExists("departments");
        assertTableExists("employees");
        assertTableExists("attendance");
        assertTableExists("leave_requests");
        assertTableExists("payroll");
        assertTableExists("performance_reviews");
        assertTableExists("notifications");
        assertTableExists("employee_photos");
        assertTableExists("company_profile");
        assertTableExists("permissions");
        assertTableExists("access_bundles");
        assertTableExists("access_roles");
        assertTableExists("user_access_roles");

        assertThat(query("SELECT count(*) FROM permissions")).isEqualTo("45");
        assertThat(query("SELECT count(*) FROM access_bundle_permissions WHERE bundle_id = "
                + "(SELECT id FROM access_bundles WHERE code = 'ADMINISTRATOR_FULL_ACCESS')"))
                .isEqualTo("45");
        assertThat(query("SELECT count(*) FROM access_bundle_permissions WHERE bundle_id = "
                + "(SELECT id FROM access_bundles WHERE code = 'HR_OPERATIONS')"))
                .isEqualTo("21");
        assertThat(query("SELECT count(*) FROM access_bundle_permissions WHERE bundle_id = "
                + "(SELECT id FROM access_bundles WHERE code = 'EMPLOYEE_SELF_SERVICE')"))
                .isEqualTo("14");
        assertThat(query("SELECT count(*) FROM access_roles")).isEqualTo("3");
        assertThat(query("SELECT count(*) FROM access_role_bundles")).isEqualTo("3");

        assertThat(query("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND table_name = 'employees'
                  AND column_name IN ('kra_pin', 'nssf_number', 'sha_number')
                """)).isEqualTo("3");

        assertThat(query("""
                SELECT count(*) FROM pg_indexes
                WHERE schemaname = current_schema()
                  AND indexname IN (
                    'uk_attendance_employee_date',
                    'uq_payroll_employee_month'
                  )
                """)).isEqualTo("2");

        assertThat(query("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND column_name = 'public_id'
                  AND is_nullable = 'NO'
                """)).isEqualTo("13");

        assertThat(query("""
                SELECT count(*) FROM pg_constraint
                WHERE connamespace = current_schema()::regnamespace
                  AND conname IN (
                    'departments_public_id_key',
                    'employees_public_id_key',
                    'users_public_id_key',
                    'attendance_public_id_key',
                    'announcement_public_id_key',
                    'leave_requests_public_id_key',
                    'notifications_public_id_key',
                    'payroll_public_id_key',
                    'performance_reviews_public_id_key',
                    'system_logs_public_id_key',
                    'company_profile_public_id_key',
                    'access_bundles_public_id_key',
                    'access_roles_public_id_key'
                  )
                """)).isEqualTo("13");

        assertThat(query("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND table_name = 'leave_requests'
                  AND column_name = 'version'
                  AND is_nullable = 'NO'
                """)).isEqualTo("1");
    }

    private static void assertTableExists(String table) throws Exception {
        assertThat(query("""
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_name = '%s'
                """.formatted(table))).isEqualTo("1");
    }

    private static String query(String sql) throws Exception {
        try (Connection connection = connection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getString(1);
        }
    }

    private static Connection connection() throws Exception {
        return DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword());
    }
}
