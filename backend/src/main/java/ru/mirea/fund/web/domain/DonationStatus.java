package ru.mirea.fund.web.domain;

public enum DonationStatus {
    NEW, CONFIRMED, COMPLETED, CANCELLED;

    public boolean allows(DonationStatus next) {
        return this == next || switch (this) {
            case NEW -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
