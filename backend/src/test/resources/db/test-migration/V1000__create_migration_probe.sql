-- Test-only migration used by FlywayMigrationIntegrationTests to prove that Flyway
-- applies versioned SQL against a fresh PostgreSQL database. It lives in a test-only
-- location, so it is never packaged with the application and only that test class
-- loads it. That test also loads db/migration: if an application migration ever uses
-- version 1000, Flyway reports a duplicate version there and the test fails.
CREATE TABLE migration_probe (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recorded_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    value_percent NUMERIC(5, 2) NOT NULL CHECK (value_percent BETWEEN 0 AND 100)
);
