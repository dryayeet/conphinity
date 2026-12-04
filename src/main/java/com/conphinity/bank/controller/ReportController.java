package com.conphinity.bank.controller;

import com.conphinity.bank.dto.report.MonthlyInterestReportDto;
import com.conphinity.bank.dto.report.TopAccountVolumeDto;
import com.conphinity.bank.service.ReportService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/monthly-interest")
    public List<MonthlyInterestReportDto> monthlyInterest(
            @RequestParam(required = false)
            @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "month must be YYYY-MM") String month) {
        return reportService.monthlyInterest(month == null ? null : YearMonth.parse(month));
    }

    @GetMapping("/top-accounts")
    public List<TopAccountVolumeDto> topAccounts(@RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return reportService.topAccounts(limit);
    }
}
