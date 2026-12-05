package com.emsi.certgen.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.emsi.certgen.config.AppProperties;
import com.emsi.certgen.entity.Admin;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(AppProperties props) {
        String secret = props.jwt() == null ? null : props.jwt().secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET manquant ou trop court : au moins 32 caractères sont requis (HS256).");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = props.jwt().expirationMs() > 0 ? props.jwt().expirationMs() : 28_800_000L;
    }

    public record IssuedToken(String token, LocalDateTime expiresAt) {}

    public IssuedToken issue(Admin admin) {
        Instant now = Instant.now();
        Instant exp = now.plusMillis(expirationMs);
        String token = Jwts.builder()
                .subject(String.valueOf(admin.getId()))
                .claim("username", admin.getUsername())
                .claim("role", admin.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key)
                .compact();
        return new IssuedToken(token, LocalDateTime.ofInstant(exp, ZoneOffset.UTC));
    }

    /** @return les claims si la signature et l'expiration sont valides, sinon null. */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
