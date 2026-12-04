package com.conphinity.bank.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Password length of 12 to 72 characters is a provisional choice (see reply).
 * The 72 cap matches BCrypt's input limit in bytes; multibyte passwords may still exceed 72 bytes.
 */
public record RegisterRequest(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank @Pattern(regexp = "^[A-Z]{5}[0-9]{4}[A-Z]$", message = "PAN must match AAAAA9999A") String panNumber,
        @NotBlank @Size(min = 12, max = 72, message = "Password must be 12 to 72 characters") String password) {
}
