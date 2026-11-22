package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "donation_notes")
public class DonationNote {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "donation_uuid")
    private Donation donation;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "author_id")
    private UserAccount author;
    @Column(nullable = false, length = 2000)
    private String body;
    private boolean pinned;
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
    @Column(nullable = false)
    private Instant updatedAt = createdAt;

    protected DonationNote() {}

    public DonationNote(Donation donation, UserAccount author, String body, boolean pinned) {
        this.donation = donation;
        this.author = author;
        edit(body, pinned);
    }

    public void edit(String body, boolean pinned) {
        this.body = body;
        this.pinned = pinned;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UserAccount getAuthor() { return author; }
    public String getBody() { return body; }
    public boolean isPinned() { return pinned; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
