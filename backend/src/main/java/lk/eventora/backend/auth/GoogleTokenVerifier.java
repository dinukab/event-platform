package lk.eventora.backend.auth;

import lk.eventora.backend.common.ServiceUnavailableException;
import lk.eventora.backend.common.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class GoogleTokenVerifier {

    private final JwtDecoder decoder;
    private final boolean configured;

    GoogleTokenVerifier(JwtDecoder decoder, @Value("${app.google.client-id}") String clientId) {
        this.decoder = decoder;
        this.configured = !clientId.isBlank();
    }

    GoogleAccount verify(String idToken) {
        if (!configured) {
            throw new ServiceUnavailableException("Google sign-in is not configured");
        }
        Jwt jwt = decode(idToken);
        String email = jwt.getClaimAsString("email");
        if (email == null || !Boolean.parseBoolean(jwt.getClaimAsString("email_verified"))) {
            throw new UnauthorizedException("Your Google email address is not verified");
        }
        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) {
            name = email.substring(0, email.indexOf('@'));
        }
        return new GoogleAccount(jwt.getSubject(), email, name.substring(0, Math.min(name.length(), 150)));
    }

    private Jwt decode(String idToken) {
        try {
            return decoder.decode(idToken);
        } catch (BadJwtException e) {
            throw new UnauthorizedException("Google sign-in failed, please try again");
        } catch (JwtException e) {
            log.error("Could not check a Google token (are Google's keys reachable?)", e);
            throw new ServiceUnavailableException("Google sign-in is unavailable right now");
        }
    }
}
