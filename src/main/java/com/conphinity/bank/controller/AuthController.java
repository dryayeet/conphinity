package com.conphinity.bank.controller;

import com.conphinity.bank.dto.auth.AuthResponse;
import com.conphinity.bank.dto.auth.LoginRequest;
import com.conphinity.bank.dto.auth.RegisterRequest;
import com.conphinity.bank.dto.auth.RegisterResponse;
import com.conphinity.bank.dto.auth.UserMeResponse;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Public. Customer onboarding. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        return authService.register(request, http.getRemoteAddr());
    }

    /** Public. Returns a Bearer access token in the body. */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, http.getRemoteAddr());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal UserPrincipal principal,
                       @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                       HttpServletRequest http) {
        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        authService.logout(token, principal, http.getRemoteAddr());
    }

    @GetMapping("/me")
    public UserMeResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        return authService.me(principal);
    }
}
