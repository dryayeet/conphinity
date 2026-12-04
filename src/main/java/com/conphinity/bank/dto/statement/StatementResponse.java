package com.conphinity.bank.dto.statement;

import java.math.BigDecimal;
import java.util.List;

/** timezone tells the client how the date bounds were interpreted and how times should be shown. */
public record StatementResponse(
        Long accountId,
        String accountNumber,
        BigDecimal currentBalance,
        int page,
        int size,
        long totalElements,
        List<StatementEntryDto> entries,
        String timezone) {
}
