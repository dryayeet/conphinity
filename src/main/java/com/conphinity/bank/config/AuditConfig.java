package com.conphinity.bank.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AuditConfig {

    /** All business time (lockout windows, timestamps) comes from this bean, so tests can control it. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
