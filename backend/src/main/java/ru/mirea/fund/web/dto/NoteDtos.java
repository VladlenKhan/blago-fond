package ru.mirea.fund.web.dto;

import jakarta.validation.constraints.*;
import ru.mirea.fund.web.domain.DonationNote;
import java.time.Instant;
import java.util.UUID;

public final class NoteDtos {
    private NoteDtos() {}

    public record Input(@NotBlank @Size(max = 2000) String body, @NotNull Boolean pinned) {}
    public record View(UUID id, UUID authorId, String author, String body, boolean pinned,
                       Instant createdAt, Instant updatedAt) {
        public static View from(DonationNote note) {
            return new View(note.getId(), note.getAuthor().getId(), note.getAuthor().getName(),
                    note.getBody(), note.isPinned(), note.getCreatedAt(), note.getUpdatedAt());
        }
    }
}
