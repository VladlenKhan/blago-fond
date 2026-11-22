package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "csv_previews")
public class CsvPreview {
    public enum Mode { INSERT_ONLY, UPSERT }

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false)
    private UUID ownerId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Mode mode;
    @Column(nullable = false, columnDefinition = "text")
    private String contents;
    @Column(nullable = false)
    private Instant expiresAt;

    protected CsvPreview() {}

    public CsvPreview(UUID ownerId, Mode mode, String contents, Instant expiresAt) {
        this.ownerId = ownerId;
        this.mode = mode;
        this.contents = contents;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public Mode getMode() { return mode; }
    public String getContents() { return contents; }
    public Instant getExpiresAt() { return expiresAt; }
}
