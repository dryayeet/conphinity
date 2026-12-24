package com.conphinity.bank.service;

import com.conphinity.bank.dto.auth.AuthResponse;
import com.conphinity.bank.dto.auth.LoginRequest;
import com.conphinity.bank.dto.auth.RegisterRequest;
import com.conphinity.bank.dto.auth.RegisterResponse;
import com.conphinity.bank.dto.auth.UserMeResponse;
import com.conphinity.bank.exception.DuplicateResourceException;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.repository.UserRepository;
import com.conphinity.bank.security.JwtService;
import com.conphinity.bank.security.TokenBlacklistService;
import com.conphinity.bank.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import static com.conphinity.bank.service.AuditLogService.CUSTOMER_REGISTERED;
import static com.conphinity.bank.service.AuditLogService.LOGIN_FAILED;
import static com.conphinity.bank.service.AuditLogService.LOGIN_SUCCESS;
import static com.conphinity.bank.service.AuditLogService.LOGOUT;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid credentials";
    private static final String REASON_LOCKED = "{\"reason\":\"ACCOUNT_LOCKED\"}";
    private static final String REASON_LOCKED_NOW = "{\"reason\":\"LOCKED_NOW\"}";

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final AuditLogService auditLogService;
    private final Clock clock;
    private final int maxFailedAttempts;
    private final Duration lockoutDuration;

    public AuthService(UserRepository userRepository,
                       CustomerRepository customerRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       TokenBlacklistService tokenBlacklistService,
                       AuditLogService auditLogService,
                       Clock clock,
                       @Value("${app.security.login.max-failed-attempts}") int maxFailedAttempts,
                       @Value("${app.security.login.lockout-minutes}") long lockoutMinutes) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.auditLogService = auditLogService;
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockoutDuration = Duration.ofMinutes(lockoutMinutes);
    }

    /** Creates User and Customer atomically. Does not log the user in. */
    @Transactional
    public RegisterResponse register(RegisterRequest request, String ipAddress) {
        String email = normalizeEmail(request.email());
        String pan = request.panNumber();

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        if (customerRepository.existsByPanNumber(pan)) {
            throw new DuplicateResourceException("PAN is already registered");
        }

        try {
            User user = userRepository.saveAndFlush(
                    new User(email, passwordEncoder.encode(request.password()), Role.CUSTOMER));
            Customer customer = customerRepository.saveAndFlush(
                    new Customer(user, request.fullName().trim(), email, pan));

            auditLogService.record(user.getUserId(), CUSTOMER_REGISTERED, "CUSTOMER",
                    String.valueOf(customer.getCustomerId()), ipAddress, null);

            return new RegisterResponse(
                    user.getUserId(),
                    customer.getCustomerId(),
                    customer.getFullName(),
                    email,
                    user.getRole(),
                    customer.getCreatedAt());
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Email or PAN is already registered");
        }
    }

    /**
     * Five consecutive failed passwords start a 15-minute lockout. While it lasts, even the correct
     * password is refused. The caller always gets the same 401, so a locked account cannot be told
     * apart from a wrong password or an unknown email. The audit row records the real reason.
     * noRollbackFor keeps the failure counter and the audit row when the request is rejected.
     */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String email = normalizeEmail(request.email());
        Instant now = clock.instant();
        Optional<User> found = userRepository.findByEmailForUpdate(email);

        if (found.isPresent() && found.get().isLockedAt(now)) {
            auditLogService.record(found.get().getUserId(), LOGIN_FAILED, "USER",
                    String.valueOf(found.get().getUserId()), ipAddress, REASON_LOCKED);
            // Spend the same time as a real check, so response time does not reveal the lockout.
            passwordEncoder.matches(request.password(), found.get().getPasswordHash());
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (AuthenticationException ex) {
            if (found.isPresent()) {
                User user = found.get();
                boolean lockedNow = user.recordFailedLogin(now, maxFailedAttempts, lockoutDuration);
                auditLogService.record(user.getUserId(), LOGIN_FAILED, "USER",
                        String.valueOf(user.getUserId()), ipAddress, lockedNow ? REASON_LOCKED_NOW : null);
            } else {
                auditLogService.record(null, LOGIN_FAILED, null, null, ipAddress, null);
            }
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = found.orElseThrow(() -> new BadCredentialsException(INVALID_CREDENTIALS));
        user.recordSuccessfulLogin(now);
        auditLogService.record(user.getUserId(), LOGIN_SUCCESS, "USER",
                String.valueOf(user.getUserId()), ipAddress, null);

        String token = jwtService.generateAccessToken(principal);
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getAccessTokenTtl().toSeconds(),
                principal.getRole(),
                principal.getCustomerId());
    }

    /** Revokes the presented token by its jti until its natural expiry. */
    @Transactional
    public void logout(String rawToken, UserPrincipal principal, String ipAddress) {
        Claims claims = jwtService.parseClaims(rawToken);
        tokenBlacklistService.revoke(
                claims.getId(),
                principal.getUserId(),
                claims.getExpiration().toInstant());
        auditLogService.record(principal.getUserId(), LOGOUT, "USER",
                String.valueOf(principal.getUserId()), ipAddress, null);
    }

    @Transactional(readOnly = true)
    public UserMeResponse me(UserPrincipal principal) {
        return new UserMeResponse(
                principal.getUserId(),
                principal.getUsername(),
                principal.getRole(),
                principal.getCustomerId());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
