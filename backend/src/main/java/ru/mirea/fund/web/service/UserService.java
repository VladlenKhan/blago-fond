package ru.mirea.fund.web.service;

import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fund.web.domain.Role;
import ru.mirea.fund.web.domain.UserAccount;
import ru.mirea.fund.web.dto.AuthDtos;
import ru.mirea.fund.web.dto.PageResponse;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.repository.SessionRepository;
import ru.mirea.fund.web.repository.UserRepository;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.security.PasswordPolicy;

import java.util.UUID;

@Service
public class UserService {
    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordEncoder encoder;
    private final PasswordPolicy passwords;
    private final AuditService audit;

    public UserService(UserRepository users, SessionRepository sessions, PasswordEncoder encoder,
                       PasswordPolicy passwords, AuditService audit) {
        this.users = users;
        this.sessions = sessions;
        this.encoder = encoder;
        this.passwords = passwords;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuthDtos.User> list(Pageable page) {
        return PageResponse.from(users.findAll(page).map(AuthDtos.User::from));
    }

    @Transactional
    public AuthDtos.ProvisionedUser create(AuthDtos.UserInput input, FundPrincipal actor) {
        String temporary = passwords.temporary();
        UserAccount user = new UserAccount(AuthService.normalize(input.email()), name(input.name()),
                input.roles(), input.active(), encoder.encode(temporary));
        users.saveAndFlush(user);
        audit.record(actor, "USER_CREATED", "USER", user.getId(), user.getEmail());
        return new AuthDtos.ProvisionedUser(AuthDtos.User.from(user), temporary);
    }

    @Transactional
    public AuthDtos.User update(UUID id, AuthDtos.UserInput input, FundPrincipal actor) {
        var admins = users.lockActiveWithRole(Role.ADMIN);
        UserAccount user = findLocked(id);
        if (admins.size() <= 1 && user.isActive() && user.getRoles().contains(Role.ADMIN)
                && (!input.active() || !input.roles().contains(Role.ADMIN))) {
            throw ApiException.conflict("В системе должен остаться активный администратор");
        }
        user.edit(AuthService.normalize(input.email()), name(input.name()), input.roles(), input.active());
        if (!user.isActive()) {
            sessions.revokeForUser(id);
        }
        audit.record(actor, "USER_UPDATED", "USER", id, user.getEmail());
        return AuthDtos.User.from(user);
    }

    @Transactional
    public AuthDtos.ProvisionedUser reset(UUID id, FundPrincipal actor) {
        UserAccount user = findLocked(id);
        String temporary = passwords.temporary();
        user.password(encoder.encode(temporary), true);
        sessions.revokeForUser(id);
        audit.record(actor, "PASSWORD_RESET", "USER", id, "Назначен временный пароль");
        return new AuthDtos.ProvisionedUser(AuthDtos.User.from(user), temporary);
    }

    private UserAccount findLocked(UUID id) {
        return users.lockById(id).orElseThrow(() -> ApiException.missing("Пользователь не найден"));
    }

    private String name(String raw) {
        String name = raw.trim();
        if (name.length() < 2) {
            throw ApiException.bad("Имя должно содержать минимум два символа");
        }
        return name;
    }
}
