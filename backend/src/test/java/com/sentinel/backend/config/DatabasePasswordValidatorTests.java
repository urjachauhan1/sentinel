package com.sentinel.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.zaxxer.hikari.HikariDataSource;

/** Unit tests: no Spring context, database, or Docker required. */
class DatabasePasswordValidatorTests {

    private final DatabasePasswordValidator validator = new DatabasePasswordValidator();

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "${SENTINEL_DB_PASSWORD}"})
    void rejectsMissingBlankOrUnresolvedPassword(String password) {
        assertThatIllegalStateException()
                .isThrownBy(() -> DatabasePasswordValidator.requireUsablePassword(password))
                .withMessage(DatabasePasswordValidator.MISSING_PASSWORD_MESSAGE);
    }

    @Test
    void acceptsConfiguredPassword() {
        assertThatNoException()
                .isThrownBy(() -> DatabasePasswordValidator.requireUsablePassword("s3cure-Random-value"));
    }

    @Test
    void errorMessageDoesNotEchoTheConfiguredValue() {
        assertThatIllegalStateException()
                .isThrownBy(() -> DatabasePasswordValidator.requireUsablePassword("${SECRET_HINT}"))
                .withMessageNotContaining("SECRET_HINT");
    }

    @Test
    void rejectsHikariDataSourceWithoutPassword() {
        try (HikariDataSource dataSource = new HikariDataSource()) {
            assertThatIllegalStateException()
                    .isThrownBy(() -> validator.postProcessBeforeInitialization(dataSource, "dataSource"));
        }
    }

    @Test
    void passesHikariDataSourceWithPasswordThroughUnchanged() {
        try (HikariDataSource dataSource = new HikariDataSource()) {
            dataSource.setPassword("s3cure-Random-value");
            assertThat(validator.postProcessBeforeInitialization(dataSource, "dataSource")).isSameAs(dataSource);
        }
    }

    @Test
    void ignoresUnrelatedBeans() {
        Object bean = new Object();
        assertThat(validator.postProcessBeforeInitialization(bean, "other")).isSameAs(bean);
    }
}
