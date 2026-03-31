package com.lpu.payment_service.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;

/*
 * WHY does payment-service need its own JwtUtil?
 * When a request arrives at payment-service, the JWT was issued by user-service.
 * payment-service needs to VERIFY (not generate) that token to know:
 *   - Is it a valid, unexpired token? (not tampered, not expired)
 *   - What role does the user have? (ROLE_USER or ROLE_ADMIN)
 *
 * ALL services use the SAME jwt.secret (from config-server) so they can all
 * verify tokens that user-service signed. This is the "shared secret" JWT pattern.
 * The key is never different across services — if it were, verification would fail.
 */
@Component
public class JwtUtil {

    // Injected from payment-service.properties (which comes from config-server)
    // Must match exactly the secret used in user-service to sign tokens.
    @Value("${jwt.secret}")
    private String secret;

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractRole(String token) {
        // "role" is a custom claim we added in user-service's JwtUtil.generateToken()
        return extractAllClaims(token).get("role", String.class);
    }

    /*
     * isTokenValid checks two things:
     *  1. The signature is valid (proves it was signed with our secret, not forged)
     *  2. The expiration date hasn't passed
     * If either check fails, the token is rejected and the request gets 401.
     */
    public boolean isTokenValid(String token) {
        try {
            return !extractAllClaims(token).getExpiration().before(new Date());
        } catch (Exception e) {
            return false; // malformed, expired, or wrong signature
        }
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Key getSignKey() {
        // IMPORTANT: use raw UTF-8 bytes, NOT Base64 decode.
        // This must match exactly how user-service's JwtUtil creates the key.
        byte[] keyBytes = secret.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
