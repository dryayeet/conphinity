package com.conphinity.bank.dto.report;

import jakarta.validation.constraints.Pattern;

/** billingMonth is YYYY-MM in Asia/Kolkata. It must have ended. When omitted, last month is used. */
public record InterestRunRequest(
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "billingMonth must be YYYY-MM")
        String billingMonth) {
}
