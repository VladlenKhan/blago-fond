package ru.mirea.fund.web.filter;

import jakarta.persistence.criteria.JoinType;
import jakarta.validation.constraints.*;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.fund.web.domain.*;
import ru.mirea.fund.web.dto.DonationDtos;
import ru.mirea.fund.web.error.ApiException;

import java.math.BigDecimal;

public record DonationFilter(@Size(max = 150) String q, @Positive Integer donorId,
                             DonationCategory category, DonationStatus status, Boolean recurring,
                             DonationPriority priority, @Pattern(regexp = DonationDtos.TAG) String tag,
                             Archive archive, @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
                             Comparison amountOp) {
    public enum Archive { ACTIVE, ARCHIVED, ALL }
    public enum Comparison { EQ, GT, GTE, LT, LTE }

    public Specification<Donation> spec() {
        if (amount == null && amountOp != null) {
            throw ApiException.bad("Для операции сравнения укажите сумму");
        }
        Archive scope = archive == null ? Archive.ACTIVE : archive;
        Specification<Donation> spec = scope == Archive.ALL ? (root, query, cb) -> cb.conjunction()
                : equal("archived", scope == Archive.ARCHIVED);
        if (q != null && !q.isBlank()) {
            String pattern = QueryRules.contains(q);
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("purpose")), pattern, '\\'),
                    cb.like(cb.lower(root.get("code")), pattern, '\\'),
                    cb.like(cb.lower(root.get("donor").get("fullName")), pattern, '\\')));
        }
        if (donorId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("donor").get("id"), donorId));
        }
        if (category != null) spec = spec.and(equal("category", category));
        if (status != null) spec = spec.and(equal("status", status));
        if (recurring != null) spec = spec.and(equal("recurring", recurring));
        if (priority != null) spec = spec.and(priority(priority));
        if (tag != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.joinSet("tags", JoinType.INNER), tag));
        }
        if (amount != null) {
            Comparison op = amountOp == null ? Comparison.EQ : amountOp;
            spec = spec.and((root, query, cb) -> switch (op) {
                case EQ -> cb.equal(root.get("amount"), amount);
                case GT -> cb.greaterThan(root.get("amount"), amount);
                case GTE -> cb.greaterThanOrEqualTo(root.get("amount"), amount);
                case LT -> cb.lessThan(root.get("amount"), amount);
                case LTE -> cb.lessThanOrEqualTo(root.get("amount"), amount);
            });
        }
        return spec;
    }

    public static Specification<Donation> priority(DonationPriority priority) {
        return (root, query, cb) -> {
            var minimum = cb.greaterThanOrEqualTo(root.get("amount"), priority.minimum());
            BigDecimal upper = priority.exclusiveMaximum();
            return upper == null ? minimum : cb.and(minimum, cb.lessThan(root.get("amount"), upper));
        };
    }

    public static Specification<Donation> equal(String field, Object value) {
        return (root, query, cb) -> cb.equal(root.get(field), value);
    }
}
