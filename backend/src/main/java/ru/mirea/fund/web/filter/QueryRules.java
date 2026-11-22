package ru.mirea.fund.web.filter;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ru.mirea.fund.web.error.ApiException;

import java.util.Locale;
import java.util.Set;

public final class QueryRules {
    private QueryRules() {}

    public static String contains(String raw) {
        return "%" + raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public static Sort sort(String raw, Set<String> allowed) {
        String[] parts = raw.split(",", -1);
        if (parts.length != 2 || !allowed.contains(parts[0])
                || !Set.of("asc", "desc").contains(parts[1])) {
            throw ApiException.bad("Недопустимое поле или направление сортировки");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        return parts[0].equals("id") ? sort : sort.and(Sort.by("id"));
    }

    public static Pageable page(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw ApiException.bad("Номер страницы начинается с 0, размер страницы от 1 до 100");
        }
        return PageRequest.of(page, size, sort);
    }
}
