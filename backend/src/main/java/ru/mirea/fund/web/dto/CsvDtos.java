package ru.mirea.fund.web.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CsvDtos {
    private CsvDtos() {}

    public record Apply(@NotNull UUID previewId) {}
    public record RowError(long row, String message) {}
    public record Result(UUID previewId, Instant expiresAt, int validRows, int invalidRows, List<RowError> errors) {}
    public record Applied(int inserted, int updated) {}
}
