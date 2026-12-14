package ru.saschoolsport.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.saschoolsport.auth.config.JwtConfig;
import ru.saschoolsport.auth.config.ServiceProperties;
import ru.saschoolsport.contracts.user.UserDto;

import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtConfig jwtConfig;
    private final ServiceProperties serviceProperties;

    private SecretKey getSignKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtConfig.getSecret());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String extractEmail(String token) {
        return extractClaim(token, claims -> claims.getSubject());
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, claims -> claims.getExpiration());
    }

    public UUID extractSessionId(String token) {
        String raw = extractClaim(token, claims -> claims.get("sessionId", String.class));
        return raw != null ? UUID.fromString(raw) : null;
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignKey())  // 👈 Используем getSignKey() напрямую
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public Boolean validateToken(String token, String email) {
        final String extractedLogin = extractEmail(token);
        return (extractedLogin.equals(email) && !isTokenExpired(token));
    }

    public String generateToken(UserDto user, UUID sessionId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.id());
        claims.put("sessionId", sessionId.toString());
        return createToken(claims, user.email());
    }

    private String createToken(Map<String, Object> claims, String email) {
        return Jwts.builder()
                .claims(claims)
                .subject(email)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + serviceProperties.getAccessTokenTtl().toMillis()))
                .signWith(getSignKey(), Jwts.SIG.HS256)  // 👈 Используем getSignKey() напрямую
                .compact();
    }
}
