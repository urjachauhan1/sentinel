-- Deliberately edited copy of db/test-migration/V1000__create_migration_probe.sql.
-- FlywayMigrationIntegrationTests validates the applied schema history against this
-- file to show that Flyway detects a changed migration through its checksum.
CREATE TABLE migration_probe (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recorded_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    value_percent NUMERIC(5, 2) NOT NULL CHECK (value_percent BETWEEN 0 AND 200)
);
