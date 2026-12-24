package com.conphinity.bank.dto.report;

import java.math.BigDecimal;

public record InterestRunResponse(
        String runId,
        String billingMonth,
        int accountsProcessed,
        BigDecimal totalInterestCredited,
        int skippedAlreadyProcessed,
        int accountsFailed) {
}
