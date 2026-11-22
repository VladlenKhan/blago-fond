package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "donations")
public class Donation {
    @Id
    @Column(name = "uuid")
    private UUID id = UUID.randomUUID();
    @Column(nullable = false, length = 40, unique = true, updatable = false)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donor_id")
    private Donor donor;
    @Column(nullable = false, length = 150)
    private String purpose;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private DonationCategory category;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private DonationStatus status = DonationStatus.NEW;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    private boolean recurring;
    private boolean archived;
    @ElementCollection
    @CollectionTable(name = "donation_tags", joinColumns = @JoinColumn(name = "donation_uuid"))
    @Column(name = "tag", nullable = false, length = 32)
    private Set<String> tags = new HashSet<>();
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now(ZoneOffset.UTC);
    @Column(nullable = false)
    private LocalDateTime updatedAt = createdAt;
    @Version
    private Long version;

    protected Donation() {}

    public Donation(String code) {
        this.code = code;
    }

    public void edit(Donor donor, String purpose, DonationCategory category, DonationStatus status,
                     BigDecimal amount, boolean recurring, Set<String> tags) {
        this.donor = donor;
        this.purpose = purpose;
        this.category = category;
        this.status = status;
        this.amount = amount;
        this.recurring = recurring;
        this.tags.retainAll(tags);
        this.tags.addAll(tags);
        touch();
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
        touch();
    }

    public void changeStatus(DonationStatus status) {
        this.status = status;
        touch();
    }

    public void changeTag(String tag, boolean add) {
        if (add) {
            tags.add(tag);
        } else {
            tags.remove(tag);
        }
        touch();
    }

    private void touch() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public Donor getDonor() { return donor; }
    public String getPurpose() { return purpose; }
    public DonationCategory getCategory() { return category; }
    public DonationStatus getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public boolean isRecurring() { return recurring; }
    public boolean isArchived() { return archived; }
    public Set<String> getTags() { return Set.copyOf(tags); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
