package com.sentinel.backend.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Stops startup before any connection attempt when the database password is missing.
 *
 * <p>Spring Boot's property binder leaves an unresolvable placeholder such as
 * {@code ${SENTINEL_DB_PASSWORD}} in place as literal text instead of failing. Without
 * this check, a missing variable would surface later as a misleading authentication
 * error, or an empty value would be sent as the password.
 *
 * <p>The check runs on the pooled {@link HikariDataSource} before it is initialized, so
 * it validates the final connection password regardless of where it came from: the
 * environment in development, or a Testcontainers service connection in tests.
 */
public class DatabasePasswordValidator implements BeanPostProcessor {

    static final String MISSING_PASSWORD_MESSAGE =
            "Database password is not configured. Set SENTINEL_DB_PASSWORD (see .env.example).";

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof HikariDataSource dataSource) {
            requireUsablePassword(dataSource.getPassword());
        }
        return bean;
    }

    static void requireUsablePassword(String password) {
        if (password == null || password.isBlank() || isUnresolvedPlaceholder(password)) {
            throw new IllegalStateException(MISSING_PASSWORD_MESSAGE);
        }
    }

    private static boolean isUnresolvedPlaceholder(String value) {
        return value.startsWith("${") && value.endsWith("}");
    }
}
