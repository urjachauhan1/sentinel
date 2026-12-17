package com.sentinel.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Verifies the database wiring of the real application context against a disposable
 * PostgreSQL container. Requires Docker.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseConnectivityIntegrationTests {

    private static final int DEVELOPMENT_DATABASE_PORT = 5433;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private PostgreSQLContainer postgres;

    @Test
    void dataSourceIsHikariPoolConnectedToTheTestContainer() {
        assertThat(dataSource).isInstanceOf(HikariDataSource.class);
        HikariDataSource hikari = (HikariDataSource) dataSource;

        assertThat(hikari.getPoolName()).isEqualTo("sentinel-db");
        assertThat(hikari.getJdbcUrl()).isEqualTo(postgres.getJdbcUrl());
        // Guards against ever running tests against the Compose development database.
        assertThat(postgres.getFirstMappedPort()).isNotEqualTo(DEVELOPMENT_DATABASE_PORT);
    }

    @Test
    void simpleQuerySucceeds() {
        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
    }

    @Test
    void serverIsPostgreSql18() {
        int versionNumber = jdbcTemplate.queryForObject("SHOW server_version_num", Integer.class);
        assertThat(versionNumber).isBetween(180000, 189999);
    }

    @Test
    void flywayInitializedWithNoPendingOrFailedMigrations() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(flyway.getConfiguration().isCleanDisabled()).isTrue();
    }

    @Test
    void hibernateDoesNotCreateApplicationTables() {
        // Only Flyway may create schema objects. With no application migrations yet,
        // the public schema holds nothing except, at most, Flyway's own history table.
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String.class);
        assertThat(tables).isSubsetOf("flyway_schema_history");
    }
}
