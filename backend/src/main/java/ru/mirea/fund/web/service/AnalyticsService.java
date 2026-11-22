package ru.mirea.fund.web.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fund.web.domain.DonationPriority;
import ru.mirea.fund.web.domain.DonationStatus;
import ru.mirea.fund.web.dto.AnalyticsSummary;
import ru.mirea.fund.web.filter.DonationFilter;
import ru.mirea.fund.web.repository.DonationRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;

@Service
public class AnalyticsService {
    private final DonationRepository donations;

    public AnalyticsService(DonationRepository donations) {
        this.donations = donations;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalyticsSummary summary() {
        long total = donations.count();
        long archived = donations.count(DonationFilter.equal("archived", true));
        long recurring = donations.count(DonationFilter.equal("recurring", true));
        Double average = donations.averageAmount();
        var status = new EnumMap<DonationStatus, Long>(DonationStatus.class);
        for (DonationStatus value : DonationStatus.values()) status.put(value, 0L);
        for (Object[] row : donations.countByStatus()) status.put((DonationStatus) row[0], (Long) row[1]);
        var priority = new EnumMap<DonationPriority, Long>(DonationPriority.class);
        for (DonationPriority value : DonationPriority.values()) {
            priority.put(value, donations.count(DonationFilter.priority(value)));
        }
        var donors = donations.countByDonor().stream()
                .map(row -> new AnalyticsSummary.DonorCount((Integer) row[0], (String) row[1], (Long) row[2])).toList();
        return new AnalyticsSummary(total, total - archived, archived, recurring,
                BigDecimal.valueOf(average == null ? 0 : average).setScale(2, RoundingMode.HALF_UP), donors, status, priority);
    }
}
