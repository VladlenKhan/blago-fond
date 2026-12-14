package ru.mirea.fund.android.util;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

public final class Validation {
    private static final String TAG = "[\\p{L}\\p{N}][\\p{L}\\p{N}_-]{0,31}";

    private Validation() {}

    public static boolean password(String value) {
        return value.length() >= 12 && value.getBytes(StandardCharsets.UTF_8).length <= 72
                && value.codePoints().anyMatch(Character::isUpperCase)
                && value.codePoints().anyMatch(Character::isLowerCase)
                && value.codePoints().anyMatch(Character::isDigit);
    }

    public static String required(String value, int min, int max, String label) {
        String text = value.trim();
        if (text.length() < min || text.length() > max) {
            throw new IllegalArgumentException(label + " · от " + min + " до " + max + " символов");
        }
        return text;
    }

    public static BigDecimal amount(String raw, boolean filter) {
        String value = raw.trim().replace(',', '.');
        if (!value.matches("[0-9]{1,7}(\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите сумму с точностью до двух знаков после запятой");
        }
        BigDecimal amount = new BigDecimal(value);
        if ((!filter && amount.signum() == 0) || amount.compareTo(BigDecimal.valueOf(1_000_000)) > 0) {
            throw new IllegalArgumentException("Сумма должна быть " + (filter ? "от 0" : "от 0,01") + " до 1 000 000 ₽");
        }
        return amount;
    }

    public static boolean code(String value) { return value.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,39}"); }

    public static String tag(String value) {
        String trimmed = value.trim();
        if (!trimmed.matches(TAG)) throw new IllegalArgumentException("Тег · до 32 букв, цифр, дефисов или подчеркиваний");
        return trimmed;
    }

    public static Set<String> tags(String value) {
        Set<String> result = new LinkedHashSet<>();
        if (!value.trim().isEmpty()) {
            for (String part : value.split(",", -1)) result.add(tag(part));
        }
        if (result.size() > 20) throw new IllegalArgumentException("Можно указать до 20 тегов");
        return result;
    }
}
