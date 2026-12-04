package com.conphinity.bank.dto.report;

import java.math.BigDecimal;

public record MonthlyInterestReportDto(
        String interestMonth,
        String accountNumber,
        String customerName,
        BigDecimal interestRate,
        BigDecimal totalInterestCredited,
        long creditEvents) {
}
