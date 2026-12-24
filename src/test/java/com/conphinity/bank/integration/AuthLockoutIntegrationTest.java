package com.conphinity.bank.integration;

import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthLockoutIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final String PASSWORD = "correct-password-123";

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void fifthFailedPasswordLocksTheAccountEvenForTheCorrectPassword() throws Exception {
        String email = "lockout-" + UUID.randomUUID() + "@test.local";
        userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.CUSTOMER));

        for (int attempt = 1; attempt <= 5; attempt++) {
            mvc.perform(login(email, "wrong-password-" + attempt))
                    .andExpect(status().isUnauthorized());
        }
        // The lock is now active. The correct password is refused, with the same 401 as a wrong one.
        mvc.perform(login(email, PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void fewerThanFiveFailuresDoNotLock() throws Exception {
        String email = "almost-" + UUID.randomUUID() + "@test.local";
        userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.CUSTOMER));

        for (int attempt = 1; attempt <= 4; attempt++) {
            mvc.perform(login(email, "wrong-password-" + attempt))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(login(email, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void unknownEmailLooksTheSameAsAWrongPassword() throws Exception {
        mvc.perform(login("nobody-" + UUID.randomUUID() + "@test.local", "wrong-password-1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void parallelGuessesCannotOutrunTheLockout() {
        String email = "parallel-" + UUID.randomUUID() + "@test.local";
        User user = userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.CUSTOMER));

        IntStream.range(0, 20).mapToObj(i -> CompletableFuture.runAsync(() -> {
            try {
                mvc.perform(login(email, "wrong-password-" + i)).andExpect(status().isUnauthorized());
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        })).toList().forEach(CompletableFuture::join);

        // Only failures that really checked the password are logged without the ACCOUNT_LOCKED reason.
        Integer checked = jdbc.queryForObject("""
                select count(*) from audit_logs where actor_user_id = ? and action = 'LOGIN_FAILED'
                and coalesce(details ->> 'reason', '') <> 'ACCOUNT_LOCKED'""", Integer.class, user.getUserId());
        assertThat(checked).isEqualTo(5);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(String email, String password) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }
}
