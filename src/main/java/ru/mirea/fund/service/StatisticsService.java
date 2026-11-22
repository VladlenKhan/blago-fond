package ru.mirea.fund.service;

import ru.mirea.fund.model.Donation;
import ru.mirea.fund.model.DonationCategory;
import ru.mirea.fund.model.DonationStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class StatisticsService {

    private final DonorService donorService = new DonorService();
    private final DonationService donationService = new DonationService();

    public List<String> buildReport() {
        List<Donation> donations = donationService.findAll();
        int donorsCount = donorService.findAll().size();

        List<String> report = new ArrayList<>();

        report.add("Всего доноров: " + donorsCount);
        report.add("Всего пожертвований: " + donations.size());
        report.add("Общая сумма пожертвований: " + totalAmount(donations) + " руб.");
        report.add("Сумма завершённых пожертвований: " + completedAmount(donations) + " руб.");
        report.add("Средняя сумма пожертвования: " + averageAmount(donations) + " руб.");
        report.add("Максимальное пожертвование: " + maxAmount(donations) + " руб.");

        report.add("");
        report.add("Количество по статусам:");
        countByStatus(donations).forEach((status, count) ->
                report.add(String.format("    %-15s %d", status.getTitle(), count)));

        report.add("");
        report.add("Сумма по направлениям:");
        sumByCategory(donations).forEach((category, sum) ->
                report.add(String.format("    %-18s %s руб.", category.getTitle(), sum)));

        report.add("");
        report.add("Топ-3 донора по сумме пожертвований:");
        topDonors(donations, 3).forEach((name, sum) ->
                report.add(String.format("    %-25s %s руб.", name, sum)));

        return report;
    }

    public List<Metric> buildMetrics(List<Donation> donations) {
        List<Metric> metrics = new ArrayList<>();

        metrics.add(new Metric("Всего доноров в базе", String.valueOf(donorService.findAll().size())));
        metrics.add(new Metric("Всего пожертвований в выборке", String.valueOf(donations.size())));
        metrics.add(new Metric("Общая сумма пожертвований", money(totalAmount(donations))));
        metrics.add(new Metric("Сумма завершённых пожертвований", money(completedAmount(donations))));
        metrics.add(new Metric("Средняя сумма пожертвования", money(averageAmount(donations))));
        metrics.add(new Metric("Максимальное пожертвование", money(maxAmount(donations))));
        metrics.add(new Metric("Минимальное пожертвование", money(minAmount(donations))));
        metrics.add(new Metric("Доля завершённых пожертвований", percent(completedShare(donations))));
        metrics.add(new Metric("Пожертвований за последние 30 дней",
                String.valueOf(countInPeriod(donations, LocalDate.now().minusDays(30), LocalDate.now()))));

        countByStatus(donations).forEach((status, count) ->
                metrics.add(new Metric("Статус: " + status.getTitle(), String.valueOf(count))));

        sumByCategory(donations).forEach((category, sum) ->
                metrics.add(new Metric("Направление: " + category.getTitle(), money(sum))));

        topDonors(donations, 3).forEach((name, sum) ->
                metrics.add(new Metric("Топ-донор: " + name, money(sum))));

        return metrics;
    }

    public long countInPeriod(List<Donation> donations, LocalDate from, LocalDate to) {
        return donations.stream()
                .map(donation -> donation.getCreatedAt().toLocalDate())
                .filter(date -> !date.isBefore(from) && !date.isAfter(to))
                .count();
    }

    public BigDecimal completedShare(List<Donation> donations) {
        if (donations.isEmpty()) {
            return BigDecimal.ZERO;
        }

        long completed = donations.stream()
                .filter(donation -> donation.getStatus() == DonationStatus.COMPLETED)
                .count();

        return BigDecimal.valueOf(completed)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(donations.size()), 1, RoundingMode.HALF_UP);
    }

    public BigDecimal minAmount(List<Donation> donations) {
        return donations.stream()
                .map(Donation::getAmount)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP) + " руб.";
    }

    private String percent(BigDecimal value) {
        return value + " %";
    }

    private BigDecimal totalAmount(List<Donation> donations) {
        return donations.stream()
                .map(Donation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal completedAmount(List<Donation> donations) {
        return donations.stream()
                .filter(donation -> donation.getStatus() == DonationStatus.COMPLETED)
                .map(Donation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal averageAmount(List<Donation> donations) {
        if (donations.isEmpty()) {
            return BigDecimal.ZERO;
        }

        return totalAmount(donations).divide(BigDecimal.valueOf(donations.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal maxAmount(List<Donation> donations) {
        return donations.stream()
                .map(Donation::getAmount)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
    }

    private Map<DonationStatus, Long> countByStatus(List<Donation> donations) {
        Map<DonationStatus, Long> result = new LinkedHashMap<>();
        for (DonationStatus status : DonationStatus.values()) {
            result.put(status, donations.stream().filter(d -> d.getStatus() == status).count());
        }
        return result;
    }

    private Map<DonationCategory, BigDecimal> sumByCategory(List<Donation> donations) {
        Map<DonationCategory, BigDecimal> result = new LinkedHashMap<>();
        for (DonationCategory category : DonationCategory.values()) {
            BigDecimal sum = donations.stream()
                    .filter(d -> d.getCategory() == category)
                    .map(Donation::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.put(category, sum);
        }
        return result;
    }

    private Map<String, BigDecimal> topDonors(List<Donation> donations, int limit) {
        return donations.stream()
                .collect(Collectors.groupingBy(Donation::getDonorName,
                        Collectors.reducing(BigDecimal.ZERO, Donation::getAmount, BigDecimal::add)))
                .entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .limit(limit)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new));
    }
}
