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
 * Verifies the one-time migration-engine cutover for databases already managed
 * by Flyway. A V7 history must be baselined by Liquibase, never replayed.
 */
class LiquibaseFlywayCutoverTests {

    private static PostgreSQLContainer postgres;

    @BeforeAll
    static void startDatabase() {
        postgres = new PostgreSQLContainer("postgres:18-alpine");
        postgres.start();
    }

    @AfterAll
    static void stopDatabase() {
        postgres.stop();
    }

    @Test
    void flywayV7DatabaseIsBaselinedWithoutReplayingMigrationSql() throws Exception {
        try (Connection connection = connection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE flyway_schema_history (
                        installed_rank integer PRIMARY KEY,
                        version varchar(50),
                        success boolean NOT NULL
                    )
                    """);
            statement.execute("""
                    INSERT INTO flyway_schema_history (installed_rank, version, success)
                    VALUES (1, '1', true), (2, '2', true), (3, '3', true),
                           (4, '4', true), (5, '5', true), (6, '6', true),
                           (7, '7', true)
                    """);
            statement.execute("CREATE TABLE cutover_sentinel (id integer PRIMARY KEY)");
            statement.execute("INSERT INTO cutover_sentinel (id) VALUES (42)");
        }

        try (Connection migrationConnection = connection()) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(migrationConnection));
            Liquibase liquibase = new Liquibase(
                    "db/changelog/db.changelog-master.xml",
                    new ClassLoaderResourceAccessor(),
                    database);
            liquibase.update(new Contexts(), new LabelExpression());
        }

        // All seven SQL changesets were recorded as MARK_RAN, not executed.
        assertThat(query("SELECT count(*) FROM databasechangelog WHERE exectype = 'MARK_RAN'"))
                .isEqualTo("7");
        assertThat(query("SELECT count(*) FROM databasechangelog")).isEqualTo("8");

        // The sentinel remains, and V1 was not replayed against this Flyway DB.
        assertThat(query("SELECT id FROM cutover_sentinel")).isEqualTo("42");
        assertThat(query("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = current_schema() AND table_name = 'employees'"))
                .isEqualTo("0");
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
