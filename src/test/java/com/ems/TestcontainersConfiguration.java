package com.ems;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Required disposable PostgreSQL 18 for database-backed integration tests.
 *
 * The container is the only datasource supplied to these test contexts. If
 * Docker/container startup fails, Spring context startup must fail as well;
 * tests must never fall back to DB_URL or any shared/external database.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:18-alpine");
    }
}
