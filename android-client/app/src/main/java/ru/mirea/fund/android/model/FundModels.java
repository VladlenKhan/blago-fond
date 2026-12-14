package ru.mirea.fund.android.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FundModels {
    private FundModels() {}

    public static final class Login {
        public final String email;
        public final String password;
        public final String clientType = "NATIVE";

        public Login(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static final class Tokens {
        public String accessToken;
        public String refreshToken;
        public User user;
    }

    public static final class User {
        public String id, name, email;
        public Set<String> roles;
        public boolean active, mustChangePassword;

        public boolean admin() { return roles.contains("ADMIN"); }
        public boolean editor() { return admin() || roles.contains("EDITOR"); }
    }

    public static final class ProvisionedUser {
        public User user;
        public String temporaryPassword;
    }

    public static final class Donation {
        public String id, code, purpose, category, status, donorName, priority, createdAt, updatedAt;
        public int donorId;
        public BigDecimal amount;
        public boolean recurring, archived;
        public List<String> tags;
        public long version;
    }

    public static final class Donor {
        public int id;
        public String fullName, email, phone, city, registeredAt;
        public boolean active;
    }

    public static final class Note {
        public String id, authorId, author, body, createdAt, updatedAt;
        public boolean pinned;
    }

    public static final class Audit {
        public String id, actor, eventType, entityType, entityId, occurredAt, details, correlationId;
    }

    public static final class Page<T> {
        public List<T> content;
        public int page, totalPages;
        public long totalElements;
    }

    public static final class Summary {
        public long total, active, archived, recurring;
        public BigDecimal averageAmount;
        public List<DonorCount> byDonor;
        public Map<String, Long> byStatus, byPriority;
    }

    public static final class DonorCount {
        public String name;
        public long count;
    }

    public static final class CsvPreview {
        public String previewId;
        public int validRows, invalidRows;
        public List<RowError> errors;
    }

    public static final class RowError {
        public long row;
        public String message;
    }

    public static final class CsvApplied {
        public int inserted, updated;
    }

    public static final class BulkResult {
        public List<String> succeeded;
        public List<BulkError> errors;
    }

    public static final class BulkError {
        public String id, message;
    }

    public static final class ApiError {
        public String message, correlationId;
        public Map<String, String> fields;
    }
}
