package ru.mirea.fund.web.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fund.web.domain.RefreshSession;
import ru.mirea.fund.web.domain.Role;
import ru.mirea.fund.web.domain.UserAccount;
import ru.mirea.fund.web.dto.AuthDtos;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.repository.CsvPreviewRepository;
import ru.mirea.fund.web.repository.SessionRepository;
import ru.mirea.fund.web.repository.UserRepository;
import ru.mirea.fund.web.security.*;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService implements ApplicationRunner {
    private final UserRepository users;
    private final SessionRepository sessions;
    private final CsvPreviewRepository previews;
    private final PasswordEncoder encoder;
    private final PasswordPolicy passwords;
    private final LoginLimits limits;
    private final JwtTokens jwt;
    private final AuditService audit;
    private final String dummyHash;
    private final String bootstrapEmail;
    private final String bootstrapName;
    private final String bootstrapPassword;

    public AuthService(UserRepository users, SessionRepository sessions, CsvPreviewRepository previews,
                       PasswordEncoder encoder, PasswordPolicy passwords, LoginLimits limits, JwtTokens jwt,
                       AuditService audit, @Value("${app.bootstrap.email}") String bootstrapEmail,
                       @Value("${app.bootstrap.name}") String bootstrapName,
                       @Value("${app.bootstrap.password}") String bootstrapPassword) {
        this.users = users;
        this.sessions = sessions;
        this.previews = previews;
        this.encoder = encoder;
        this.passwords = passwords;
        this.limits = limits;
        this.jwt = jwt;
        this.audit = audit;
        this.bootstrapEmail = normalize(bootstrapEmail);
        this.bootstrapName = bootstrapName;
        this.bootstrapPassword = bootstrapPassword;
        this.dummyHash = encoder.encode(passwords.temporary());
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() == 0) {
            passwords.validate(bootstrapPassword);
            users.save(new UserAccount(bootstrapEmail, bootstrapName, Set.of(Role.ADMIN), true,
                    encoder.encode(bootstrapPassword)));
        }
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.Tokens login(AuthDtos.Login input, String remoteAddress) {
        String email = normalize(input.email());
        limits.attempt(email, remoteAddress);
        UserAccount account = users.idForEmail(email).flatMap(users::lockById).orElse(null);
        boolean matches = PasswordPolicy.withinBcryptLimit(input.password())
                && encoder.matches(input.password(), account == null ? dummyHash : account.getPasswordHash());
        if (account == null || !matches || !account.isActive() || !email.equals(account.getEmail())) {
            audit.record(account == null ? null : account.getId(), email, "LOGIN_FAILED", "USER",
                    account == null ? null : account.getId(), "Неудачная попытка входа");
            throw unauthorized("Неверные учетные данные");
        }
        limits.successful(email);
        audit.record(account.getId(), email, "LOGIN", "USER", account.getId(), "Вход в систему");
        return newSession(account);
    }

    @Transactional
    public AuthDtos.Tokens refresh(String rawToken) {
        String hash = jwt.hash(rawToken);
        UUID userId = sessions.userIdForToken(hash).orElseThrow(this::invalidRefresh);
        UserAccount account = users.lockById(userId).filter(UserAccount::isActive).orElseThrow(this::invalidRefresh);
        RefreshSession session = sessions.lockByToken(hash)
                .filter(value -> value.getExpiresAt().isAfter(Instant.now())).orElseThrow(this::invalidRefresh);
        String next = jwt.refresh();
        session.rotate(jwt.hash(next));
        return response(account, session, next);
    }

    @Transactional
    public void logout(FundPrincipal actor, String rawToken) {
        users.lockById(actor.id()).orElseThrow(this::invalidRefresh);
        RefreshSession session = sessions.lockByToken(jwt.hash(rawToken))
                .filter(value -> value.getUserId().equals(actor.id())).orElseThrow(this::invalidRefresh);
        sessions.delete(session);
        audit.record(actor, "LOGOUT", "USER", actor.id(), "Сессия отозвана");
    }

    @Transactional(readOnly = true)
    public AuthDtos.User current(FundPrincipal principal) {
        return users.findById(principal.id()).map(AuthDtos.User::from)
                .orElseThrow(() -> unauthorized("Требуется авторизация"));
    }

    @Transactional
    public AuthDtos.Tokens changePassword(FundPrincipal actor, AuthDtos.PasswordChange input) {
        UserAccount account = users.lockById(actor.id()).filter(UserAccount::isActive).orElseThrow(this::invalidRefresh);
        if (!PasswordPolicy.withinBcryptLimit(input.currentPassword())
                || !encoder.matches(input.currentPassword(), account.getPasswordHash())) {
            throw ApiException.bad("Текущий пароль неверен");
        }
        passwords.validate(input.newPassword());
        if (input.newPassword().equals(input.currentPassword())) {
            throw ApiException.bad("Новый пароль должен отличаться от текущего");
        }
        account.password(encoder.encode(input.newPassword()), false);
        sessions.revokeForUser(account.getId());
        audit.record(actor, "PASSWORD_CHANGED", "USER", actor.id(), "Пароль изменен");
        return newSession(account);
    }

    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void cleanup() {
        Instant now = Instant.now();
        sessions.deleteExpired(now);
        previews.deleteExpired(now);
    }

    private AuthDtos.Tokens newSession(UserAccount account) {
        String rawToken = jwt.refresh();
        RefreshSession session = sessions.save(new RefreshSession(account, jwt.hash(rawToken), jwt.sessionExpires()));
        return response(account, session, rawToken);
    }

    private AuthDtos.Tokens response(UserAccount account, RefreshSession session, String rawToken) {
        return new AuthDtos.Tokens(jwt.access(account.getId(), session.getId()), rawToken,
                jwt.accessSeconds(), AuthDtos.User.from(account));
    }

    public static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private ApiException invalidRefresh() { return unauthorized("Refresh-сессия недействительна"); }

    private ApiException unauthorized(String message) { return new ApiException(HttpStatus.UNAUTHORIZED, message); }
}
