package ru.mirea.fund.web.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.fund.web.error.ApiErrors;
import ru.mirea.fund.web.repository.SessionRepository;
import ru.mirea.fund.web.repository.UserRepository;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class BearerFilter extends OncePerRequestFilter {
    private final JwtTokens tokens;
    private final UserRepository users;
    private final SessionRepository sessions;
    private final ApiErrors errors;

    public BearerFilter(JwtTokens tokens, UserRepository users, SessionRepository sessions, ApiErrors errors) {
        this.tokens = tokens;
        this.users = users;
        this.sessions = sessions;
        this.errors = errors;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws IOException, ServletException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            if (!authenticate(authorization.substring(7))) {
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                errors.write(request, response, HttpStatus.UNAUTHORIZED, "Недействительный или истекший токен");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean authenticate(String token) {
        UUID userId;
        UUID sessionId;
        try {
            Claims claims = tokens.read(token);
            userId = UUID.fromString(claims.getSubject());
            sessionId = UUID.fromString(claims.get("sid", String.class));
        } catch (JwtException | IllegalArgumentException | NullPointerException ex) {
            return false;
        }
        if (!sessions.existsByIdAndUser_IdAndExpiresAtAfter(sessionId, userId, Instant.now())) {
            return false;
        }
        return users.findById(userId).filter(user -> user.isActive()).map(user -> {
            var principal = new FundPrincipal(userId, user.getEmail(), user.getRoles(), user.isMustChangePassword());
            var authorities = user.isMustChangePassword() ? List.of(new SimpleGrantedAuthority("PASSWORD_CHANGE"))
                    : user.getRoles().stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList();
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities));
            return true;
        }).orElse(false);
    }
}
