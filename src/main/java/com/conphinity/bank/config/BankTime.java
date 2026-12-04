package com.conphinity.bank.config;

import java.time.ZoneId;

/** The bank's business timezone. Used for statement date bounds, interest months, and report periods. */
public final class BankTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private BankTime() {
    }
}
