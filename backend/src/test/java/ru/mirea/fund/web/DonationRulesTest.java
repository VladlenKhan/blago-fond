package ru.mirea.fund.web;

import org.junit.jupiter.api.Test;
import ru.mirea.fund.web.domain.DonationPriority;
import ru.mirea.fund.web.domain.DonationStatus;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.security.LoginLimits;
import ru.mirea.fund.web.security.PasswordPolicy;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DonationRulesTest {
    @Test
    void priorityAtAmountBoundaries() {
        assertThat(DonationPriority.of(new BigDecimal("24999.99"))).isEqualTo(DonationPriority.LOW);
        assertThat(DonationPriority.of(new BigDecimal("25000.00"))).isEqualTo(DonationPriority.MEDIUM);
        assertThat(DonationPriority.of(new BigDecimal("99999.99"))).isEqualTo(DonationPriority.MEDIUM);
        assertThat(DonationPriority.of(new BigDecimal("100000.00"))).isEqualTo(DonationPriority.HIGH);
    }

    @Test
    void donationStatusFollowsTheExistingWorkflow() {
        assertThat(DonationStatus.NEW.allows(DonationStatus.COMPLETED)).isFalse();
        assertThat(DonationStatus.NEW.allows(DonationStatus.CONFIRMED)).isTrue();
        assertThat(DonationStatus.CONFIRMED.allows(DonationStatus.COMPLETED)).isTrue();
        assertThat(DonationStatus.COMPLETED.allows(DonationStatus.CANCELLED)).isFalse();
    }

    @Test
    void passwordPolicyChecksStrengthAndBcryptByteLimit() {
        PasswordPolicy policy = new PasswordPolicy();
        policy.validate("Достаточный1Пароль!");
        assertThatThrownBy(() -> policy.validate("no-uppercase-1")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> policy.validate("Aa1" + "я".repeat(35))).isInstanceOf(ApiException.class);
        policy.validate(policy.temporary());
    }

    @Test
    void loginLimiterBlocksRepeatedAttemptsAcrossAddresses() {
        LoginLimits limits = new LoginLimits();
        for (int attempt = 0; attempt < 5; attempt++) {
            limits.attempt("reader@example.org", "127.0.0." + attempt);
        }
        assertThatThrownBy(() -> limits.attempt("reader@example.org", "127.0.0.55"))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.status().value()).isEqualTo(429));
        limits.successful("reader@example.org");
        limits.attempt("reader@example.org", "127.0.0.55");
    }
}
