package lk.eventora.backend.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.crypto.SecretKey;
import lk.eventora.backend.users.Role;
import lk.eventora.backend.users.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class JwtService {

    private static final String TYPE = "type";
    private static final String ROLES = "roles";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessLifetime;
    private final Duration refreshLifetime;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-minutes}") long accessMinutes,
            @Value("${app.jwt.refresh-days}") long refreshDays) {
        if (secret.isBlank()) {
            log.warn("JWT_SECRET is not set: using a random key, so logins end when the backend restarts");
            this.key = Jwts.SIG.HS256.key().build();
        } else {
            // throws if the secret is shorter than 32 bytes
            this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
        this.accessLifetime = Duration.ofMinutes(accessMinutes);
        this.refreshLifetime = Duration.ofDays(refreshDays);
    }

    public String accessToken(User user) {
        return token(user, ACCESS, accessLifetime);
    }

    public String refreshToken(User user) {
        return token(user, REFRESH, refreshLifetime);
    }

    public Optional<AuthUser> parseAccessToken(String token) {
        return parse(token, ACCESS).map(claims -> {
            Set<Role> roles = EnumSet.noneOf(Role.class);
            List<?> names = claims.get(ROLES, List.class);
            names.forEach(name -> roles.add(Role.valueOf(name.toString())));
            return new AuthUser(Long.valueOf(claims.getSubject()), roles);
        });
    }

    public Optional<Long> parseRefreshToken(String token) {
        return parse(token, REFRESH).map(claims -> Long.valueOf(claims.getSubject()));
    }

    private String token(User user, String type, Duration lifetime) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim(TYPE, type)
                .claim(ROLES, user.getRoles().stream().map(Role::name).toList())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(lifetime)))
                .signWith(key)
                .compact();
    }

    /** Empty when the token is forged, expired, malformed or of the other type. */
    private Optional<Claims> parse(String token, String type) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return type.equals(claims.get(TYPE)) ? Optional.of(claims) : Optional.empty();
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
