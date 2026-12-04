package com.conphinity.bank.config;

import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One-shot CLI that creates a single ADMIN user, then exits. It runs only under the
 * "admin-provision" profile, which scripts/provision-admin.sh starts. Credentials come from
 * the environment and are never logged. Exit codes: 0 created, 2 input or policy problem,
 * 1 unexpected failure.
 */
@Component
@Profile("admin-provision")
public class AdminProvisioner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminProvisioner.class);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD = 12;
    private static final int MAX_PASSWORD = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConfigurableApplicationContext context;
    private final String email;
    private final String password;

    public AdminProvisioner(UserRepository userRepository,
                            PasswordEncoder passwordEncoder,
                            ConfigurableApplicationContext context,
                            @Value("${app.provision.admin.email:}") String email,
                            @Value("${app.provision.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.context = context;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        int exitCode;
        try {
            exitCode = provision();
        } catch (RuntimeException ex) {
            log.error("Admin provisioning failed: {}", ex.getClass().getSimpleName());
            exitCode = 1;
        }
        context.close();
        System.exit(exitCode);
    }

    private int provision() {
        if (email.isBlank() || password.isBlank()) {
            log.error("PROVISION_ADMIN_EMAIL and PROVISION_ADMIN_PASSWORD must both be set");
            return 2;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(normalized).matches()) {
            log.error("Admin email is not a valid address");
            return 2;
        }
        if (password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD) {
            log.error("Admin password must be 12 to 72 characters");
            return 2;
        }
        if (userRepository.existsByEmail(normalized)) {
            log.error("A user with that email already exists. Nothing was changed.");
            return 2;
        }
        userRepository.save(new User(normalized, passwordEncoder.encode(password), Role.ADMIN));
        log.info("Admin user created");
        return 0;
    }
}
