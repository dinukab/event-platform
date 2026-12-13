package lk.eventora.backend.auth;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
class GoogleConfig {

    private static final String KEYS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final List<String> ISSUERS = List.of("accounts.google.com", "https://accounts.google.com");

    @Bean
    JwtDecoder googleJwtDecoder(@Value("${app.google.client-id}") String clientId) {
        // Google's public keys are downloaded on first use, not at startup
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(KEYS_URL).build();
        decoder.setJwtValidator(validator(clientId));
        return decoder;
    }

    /** Signature is checked by the decoder; this checks who issued the token, for whom, and until when. */
    static OAuth2TokenValidator<Jwt> validator(String clientId) {
        return JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, exp -> exp != null),
                new JwtClaimValidator<Object>(JwtClaimNames.ISS,
                        iss -> iss != null && ISSUERS.contains(iss.toString())),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(clientId)));
    }
}
