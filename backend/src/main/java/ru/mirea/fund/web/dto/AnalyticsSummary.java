package ru.mirea.fund.web.dto;

import ru.mirea.fund.web.domain.DonationPriority;
import ru.mirea.fund.web.domain.DonationStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record AnalyticsSummary(long total, long active, long archived, long recurring,
                               BigDecimal averageAmount, List<DonorCount> byDonor,
                               Map<DonationStatus, Long> byStatus, Map<DonationPriority, Long> byPriority) {
    public record DonorCount(int donorId, String name, long count) {}
}
