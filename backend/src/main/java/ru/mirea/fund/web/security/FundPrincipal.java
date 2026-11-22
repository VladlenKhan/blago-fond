package ru.mirea.fund.web.security;

import ru.mirea.fund.web.domain.Role;

import java.util.Set;
import java.util.UUID;

public record FundPrincipal(UUID id, String email, Set<Role> roles, boolean mustChangePassword) {}
