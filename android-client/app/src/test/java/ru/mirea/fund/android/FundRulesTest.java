package ru.mirea.fund.android;

import org.junit.Test;
import ru.mirea.fund.android.util.FundFormat;
import ru.mirea.fund.android.util.Validation;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.Assert.*;

public class FundRulesTest {
    @Test public void passwordMatchesBackendRulesAndBcryptByteLimit() {
        assertTrue(Validation.password("ТестовыйПароль2!"));
        assertFalse(Validation.password("short2A"));
        assertFalse(Validation.password("беззаглавных123"));
        assertFalse(Validation.password("Aa12" + new String(new char[35]).replace('\0', 'я')));
    }

    @Test public void validatesDonationAmountAndTags() {
        assertEquals(new BigDecimal("25000.15"), Validation.amount("25000,15", false));
        assertEquals(Set.of("школа", "ежемесячно"), Validation.tags("школа, ежемесячно, школа"));
        assertThrows(IllegalArgumentException.class, () -> Validation.amount("1.234", false));
        assertThrows(IllegalArgumentException.class, () -> Validation.amount("0", false));
        assertThrows(IllegalArgumentException.class, () -> Validation.tags("сбор с пробелами"));
    }

    @Test public void translatesKnownStatusAndKeepsUnknownValue() {
        assertEquals("Подтверждено", FundFormat.status("CONFIRMED"));
        assertEquals("Завершено", FundFormat.status("COMPLETED"));
        assertEquals("FUTURE_STATUS", FundFormat.status("FUTURE_STATUS"));
        assertEquals("—", FundFormat.status(null));
    }
}
