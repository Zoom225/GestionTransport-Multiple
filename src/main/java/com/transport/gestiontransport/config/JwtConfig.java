package com.transport.gestiontransport.config;

import com.transport.gestiontransport.entity.enums.TypeCompte;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Component
public class JwtConfig {

    private final SecretKey signingKey;
    private final JwtParser parser;
    private final long expiration;

    public JwtConfig(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration}") long expiration) {
        if (expiration <= 0) {
            throw new IllegalArgumentException("La durée de validité JWT doit être positive.");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32 || secret.chars().distinct().count() < 16) {
            throw new IllegalArgumentException("JWT_SECRET doit contenir au moins 32 octets et 16 caractères distincts.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
        this.parser = Jwts.parser().verifyWith(signingKey).build();
        this.expiration = expiration;
    }

    public String generateToken(IdentiteJwt identite) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(identite.subject())
                .claim("typeCompte", identite.typeCompte().name())
                .claim("role", identite.role())
                .claim("compteId", identite.compteId())
                .claim("versionSession", identite.versionSession())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expiration)))
                .signWith(signingKey)
                .compact();
    }

    Optional<IdentiteJwt> readVerifiedClaims(String token) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            String subject = claims.getSubject();
            String role = claims.get("role", String.class);
            String type = claims.get("typeCompte", String.class);
            Long id = claims.get("compteId", Long.class);
            Long version = claims.get("versionSession", Long.class);
            if (type == null || subject == null || subject.isBlank() || role == null || role.isBlank()
                    || id == null || version == null || claims.getExpiration() == null) {
                return Optional.empty();
            }
            return Optional.of(new IdentiteJwt(TypeCompte.valueOf(type), subject, role, id, version));
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
