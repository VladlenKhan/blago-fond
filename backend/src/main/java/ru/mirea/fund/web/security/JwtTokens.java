package ru.mirea.fund.web.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class JwtTokens {
    private final SecureRandom random = new SecureRandom();
    private final SecretKey key;
    private final JwtParser parser;
    private final String issuer;
    private final Duration accessLifetime;
    private final Duration refreshLifetime;

    public JwtTokens(@Value("${app.jwt.secret-base64}") String secret, @Value("${app.jwt.issuer}") String issuer,
                     @Value("${app.jwt.access-minutes}") long minutes, @Value("${app.jwt.refresh-days}") long days) {
        if (minutes < 1 || minutes > 30 || days < 1 || days > 30) {
            throw new IllegalArgumentException("Некорректный срок жизни JWT или refresh-сессии");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.issuer = issuer;
        this.parser = Jwts.parser().verifyWith(key).requireIssuer(issuer).build();
        this.accessLifetime = Duration.ofMinutes(minutes);
        this.refreshLifetime = Duration.ofDays(days);
    }

    public String access(UUID userId, UUID sessionId) {
        Instant now = Instant.now();
        return Jwts.builder().subject(userId.toString()).claim("sid", sessionId.toString()).issuer(issuer)
                .id(UUID.randomUUID().toString()).issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessLifetime))).signWith(key).compact();
    }

    public Claims read(String token) {
        return parser.parseSignedClaims(token).getPayload();
    }

    public String refresh() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hash(String rawToken) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    public long accessSeconds() { return accessLifetime.toSeconds(); }
    public Instant sessionExpires() { return Instant.now().plus(refreshLifetime); }
}
