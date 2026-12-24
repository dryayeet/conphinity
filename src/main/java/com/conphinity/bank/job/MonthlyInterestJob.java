package com.conphinity.bank.job;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.report.InterestRunResponse;
import com.conphinity.bank.service.InterestService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

/**
 * Runs at 00:05 (Asia/Kolkata) on the 1st and bills the month that just ended. ShedLock ensures that only one
 * replica runs it. Per-account idempotency keys make a second run harmless anyway.
 */
@Component
public class MonthlyInterestJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyInterestJob.class);

    private final InterestService interestService;

    public MonthlyInterestJob(InterestService interestService) {
        this.interestService = interestService;
    }

    @Scheduled(cron = "0 5 0 1 * ?", zone = "Asia/Kolkata")
    @SchedulerLock(name = "monthlyInterestJob", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        InterestRunResponse result = interestService.runForMonth(YearMonth.now(BankTime.ZONE).minusMonths(1), null, null);
        log.info("Scheduled interest run {} for {}: {} credited, {} already processed, {} failed",
                result.runId(), result.billingMonth(), result.accountsProcessed(), result.skippedAlreadyProcessed(),
                result.accountsFailed());
    }
}
