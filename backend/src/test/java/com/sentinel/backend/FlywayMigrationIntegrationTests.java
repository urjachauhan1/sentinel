package com.sentinel.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Map;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.ValidateResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs a test-only migration through the application's Flyway setup on a fresh
 * PostgreSQL container. The extra location gives this class its own application
 * context and therefore its own container. Requires Docker.
 */
@SpringBootTest(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/test-migration")
@Import(TestcontainersConfiguration.class)
class FlywayMigrationIntegrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Test
    void migrationIsRecordedInSchemaHistoryWithChecksum() {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT type, script, checksum, success FROM flyway_schema_history WHERE version = '1000'");

        assertThat(row)
                .containsEntry("type", "SQL")
                .containsEntry("script", "V1000__create_migration_probe.sql")
                .containsEntry("success", true);
        assertThat(row.get("checksum")).isNotNull();
    }

    @Test
    void migratedTableUsesTimezoneAwareTimestampAndEnforcesConstraint() {
        String recordedAtType = jdbcTemplate.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_name = 'migration_probe' AND column_name = 'recorded_at'",
                String.class);
        assertThat(recordedAtType).isEqualTo("timestamp with time zone");

        assertThat(jdbcTemplate.update("INSERT INTO migration_probe (value_percent) VALUES (?)", 42.5))
                .isEqualTo(1);
        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> jdbcTemplate.update(
                        "INSERT INTO migration_probe (value_percent) VALUES (?)", 150));
    }

    @Test
    void editingAnAppliedMigrationIsDetectedByChecksumValidation() {
        // Validation only reads the schema history. It does not change the database.
        ValidateResult result = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/test-migration-edited")
                .load()
                .validateWithResult();

        assertThat(result.validationSuccessful).isFalse();
        assertThat(result.getAllErrorMessages()).containsIgnoringCase("checksum mismatch");
    }
}
