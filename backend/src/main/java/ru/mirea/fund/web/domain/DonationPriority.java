package ru.mirea.fund.web.domain;

import java.math.BigDecimal;

public enum DonationPriority {
    HIGH("100000"), MEDIUM("25000"), LOW("0");

    private final BigDecimal minimum;

    DonationPriority(String minimum) {
        this.minimum = new BigDecimal(minimum);
    }

    public BigDecimal minimum() {
        return minimum;
    }

    public BigDecimal exclusiveMaximum() {
        return switch (this) {
            case LOW -> MEDIUM.minimum;
            case MEDIUM -> HIGH.minimum;
            case HIGH -> null;
        };
    }

    public static DonationPriority of(BigDecimal amount) {
        for (DonationPriority priority : values()) {
            if (amount.compareTo(priority.minimum) >= 0) {
                return priority;
            }
        }
        return LOW;
    }
}
