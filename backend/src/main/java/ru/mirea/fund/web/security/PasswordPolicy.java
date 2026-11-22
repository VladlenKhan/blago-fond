package ru.mirea.fund.web.security;

import org.springframework.stereotype.Component;
import ru.mirea.fund.web.error.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class PasswordPolicy {
    private final SecureRandom random = new SecureRandom();

    public static boolean withinBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public void validate(String password) {
        if (password.length() < 12 || !withinBcryptLimit(password)
                || !password.codePoints().anyMatch(Character::isUpperCase)
                || !password.codePoints().anyMatch(Character::isLowerCase)
                || !password.codePoints().anyMatch(Character::isDigit)) {
            throw ApiException.bad("Пароль должен содержать от 12 символов, заглавную и строчную буквы и цифру, до 72 байт UTF-8.");
        }
    }

    public String temporary() {
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        return "Aa1!" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
