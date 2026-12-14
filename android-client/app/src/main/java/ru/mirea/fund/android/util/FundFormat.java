package ru.mirea.fund.android.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class FundFormat {
    public static final Map<String, String> STATUSES = choices("NEW", "Новое", "CONFIRMED", "Подтверждено",
            "COMPLETED", "Завершено", "CANCELLED", "Отменено");
    public static final Map<String, String> CATEGORIES = choices("MEDICINE", "Медицина", "EDUCATION", "Образование",
            "CHILDREN", "Дети", "ANIMALS", "Животные", "ECOLOGY", "Экология");
    public static final Map<String, String> PRIORITIES = choices("LOW", "Низкий", "MEDIUM", "Средний", "HIGH", "Высокий");
    public static final Map<String, String> ROLES = choices("VIEWER", "Наблюдатель", "EDITOR", "Редактор", "ADMIN", "Администратор");
    private static final Locale RU = new Locale("ru", "RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", RU)
            .withZone(ZoneId.systemDefault());

    private FundFormat() {}

    public static Map<String, String> choices(String... pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) result.put(pairs[i], pairs[i + 1]);
        return result;
    }

    public static Map<String, String> any(Map<String, String> options) {
        Map<String, String> result = choices("", "Все");
        result.putAll(options);
        return result;
    }

    public static String label(Map<String, String> choices, String code) {
        return code == null ? "—" : choices.getOrDefault(code, code);
    }

    public static String money(BigDecimal value) {
        return value == null ? "—" : NumberFormat.getCurrencyInstance(RU).format(value);
    }

    public static String timestamp(String value) {
        if (value == null || value.isEmpty()) return "—";
        try {
            Instant time = value.endsWith("Z") ? Instant.parse(value) : LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
            return DATE.format(time);
        } catch (RuntimeException ignored) {
            return value;
        }
    }

    public static String status(String code) { return label(STATUSES, code); }
}
