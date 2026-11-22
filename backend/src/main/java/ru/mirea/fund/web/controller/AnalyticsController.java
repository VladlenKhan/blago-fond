package ru.mirea.fund.web.controller;

import org.springframework.web.bind.annotation.*;
import ru.mirea.fund.web.dto.AnalyticsSummary;
import ru.mirea.fund.web.service.AnalyticsService;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) { this.analytics = analytics; }

    @GetMapping("/summary")
    AnalyticsSummary summary() { return analytics.summary(); }
}
