package com.conphinity.bank.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Shares one PostgreSQL 16 container across all integration test classes. The container starts
 * once per JVM, so the Spring context cache stays valid. Flyway runs V1 to V6 on it.
 * The app connects as conphinity_app, which is created by the init script.
 * Requires Docker on the machine running the tests.
 */
@SpringBootTest
public abstract class AbstractPostgresIntegrationTest {

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine").withInitScript("db/test-init-app-role.sql");

    static {
        POSTGRES.start();
    }

    private static final String JWT_SECRET = newSecret();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "conphinity_app");
        registry.add("spring.datasource.password", () -> "test-only");
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
        registry.add("app.jwt.secret", () -> JWT_SECRET);
    }

    private static String newSecret() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    /** Test helpers shared by the integration tests. */
    protected static String pan() {
        SecureRandom random = new SecureRandom();
        String letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) sb.append(letters.charAt(random.nextInt(26)));
        for (int i = 0; i < 4; i++) sb.append(random.nextInt(10));
        sb.append(letters.charAt(random.nextInt(26)));
        return sb.toString();
    }

    protected static String accountNumber() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder("9");
        for (int i = 0; i < 11; i++) sb.append(random.nextInt(10));
        return sb.toString();
    }
}
