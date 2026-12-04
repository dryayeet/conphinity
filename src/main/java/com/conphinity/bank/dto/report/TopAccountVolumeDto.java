package com.conphinity.bank.dto.report;

import com.conphinity.bank.model.enums.AccountType;

import java.math.BigDecimal;

public record TopAccountVolumeDto(
        long volumeRank,
        Long accountId,
        String accountNumber,
        String customerName,
        AccountType accountType,
        long transactionCount,
        BigDecimal totalVolume) {
}
