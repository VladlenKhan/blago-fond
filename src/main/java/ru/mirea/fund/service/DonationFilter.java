package ru.mirea.fund.service;

import ru.mirea.fund.model.DonationCategory;
import ru.mirea.fund.model.DonationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DonationFilter {

    private String text;
    private DonationCategory category;
    private DonationStatus status;
    private Integer donorId;
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private BigDecimal amountFrom;
    private BigDecimal amountTo;

    public String getText() {
        return text;
    }

    public DonationFilter setText(String text) {
        this.text = text;
        return this;
    }

    public DonationCategory getCategory() {
        return category;
    }

    public DonationFilter setCategory(DonationCategory category) {
        this.category = category;
        return this;
    }

    public DonationStatus getStatus() {
        return status;
    }

    public DonationFilter setStatus(DonationStatus status) {
        this.status = status;
        return this;
    }

    public Integer getDonorId() {
        return donorId;
    }

    public DonationFilter setDonorId(Integer donorId) {
        this.donorId = donorId;
        return this;
    }

    public LocalDate getDateFrom() {
        return dateFrom;
    }

    public DonationFilter setDateFrom(LocalDate dateFrom) {
        this.dateFrom = dateFrom;
        return this;
    }

    public LocalDate getDateTo() {
        return dateTo;
    }

    public DonationFilter setDateTo(LocalDate dateTo) {
        this.dateTo = dateTo;
        return this;
    }

    public BigDecimal getAmountFrom() {
        return amountFrom;
    }

    public DonationFilter setAmountFrom(BigDecimal amountFrom) {
        this.amountFrom = amountFrom;
        return this;
    }

    public BigDecimal getAmountTo() {
        return amountTo;
    }

    public DonationFilter setAmountTo(BigDecimal amountTo) {
        this.amountTo = amountTo;
        return this;
    }
}
