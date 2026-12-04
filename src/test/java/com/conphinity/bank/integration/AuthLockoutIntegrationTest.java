package com.conphinity.bank.integration;

import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthLockoutIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final String PASSWORD = "correct-password-123";

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void fifthFailedPasswordLocksTheAccountEvenForTheCorrectPassword() throws Exception {
        String email = "lockout-" + UUID.randomUUID() + "@test.local";
        userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.CUSTOMER));

        for (int attempt = 1; attempt <= 5; attempt++) {
            mvc.perform(login(email, "wrong-password-" + attempt))
                    .andExpect(status().isUnauthorized());
        }
        // The lock is now active. The correct password is refused without being checked.
        mvc.perform(login(email, PASSWORD)).andExpect(status().isLocked());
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

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(String email, String password) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }
}
