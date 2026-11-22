package ru.mirea.fund.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ru.mirea.fund.web.domain.Donation;
import ru.mirea.fund.web.domain.DonationCategory;
import ru.mirea.fund.web.domain.DonationPriority;
import ru.mirea.fund.web.domain.DonationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class DonationDtos {
    public static final String CODE = "[A-Za-z0-9][A-Za-z0-9_.-]{0,39}";
    public static final String TAG = "[\\p{L}\\p{N}][\\p{L}\\p{N}_-]{0,31}";

    private DonationDtos() {}

    public record Input(@NotBlank @Pattern(regexp = CODE) String code,
                        @NotNull @Valid Data data) {}

    public record Update(@NotNull @PositiveOrZero Long version, @NotNull @Valid Data data) {}

    public record Data(@NotNull @Positive Integer donorId,
                       @NotBlank @Size(min = 3, max = 150) String purpose,
                       @NotNull DonationCategory category,
                       @NotNull DonationStatus status,
                       @NotNull @DecimalMin(value = "0.01") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal amount,
                       @NotNull Boolean recurring,
                       @NotNull @Size(max = 20) Set<@NotNull @Pattern(regexp = TAG) String> tags) {}

    public record View(UUID id, String code, int donorId, String donorName, String purpose,
                       DonationCategory category, DonationStatus status, BigDecimal amount,
                       boolean recurring, boolean archived, Set<String> tags, DonationPriority priority,
                       LocalDateTime createdAt, LocalDateTime updatedAt, long version) {
        public static View from(Donation donation) {
            return new View(donation.getId(), donation.getCode(), donation.getDonor().getId(),
                    donation.getDonor().getFullName(), donation.getPurpose(), donation.getCategory(),
                    donation.getStatus(), donation.getAmount(), donation.isRecurring(), donation.isArchived(),
                    new TreeSet<>(donation.getTags()), DonationPriority.of(donation.getAmount()),
                    donation.getCreatedAt(), donation.getUpdatedAt(), donation.getVersion());
        }
    }

    public enum Operation { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }
    public record Bulk(@NotEmpty @Size(max = 100) Set<@NotNull UUID> ids,
                       @NotNull Operation operation, DonationStatus status, @Pattern(regexp = TAG) String tag) {}
    public record BulkError(UUID id, int status, String message) {}
    public record BulkResult(List<UUID> succeeded, List<BulkError> errors) {}
}
