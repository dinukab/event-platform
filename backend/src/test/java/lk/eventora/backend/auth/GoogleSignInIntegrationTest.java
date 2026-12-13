package lk.eventora.backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.JWKSet;
import java.time.Instant;
import java.util.List;
import lk.eventora.backend.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@TestPropertySource(properties = "app.google.client-id=test-client")
@Import(GoogleSignInIntegrationTest.TestKeys.class)
class GoogleSignInIntegrationTest extends IntegrationTest {

    private static final RSAKey GOOGLE_KEY = newKey();
    private static final String ISSUER = "https://accounts.google.com";

    @TestConfiguration
    static class TestKeys {

        /** Same checks as production, but trusting the test key instead of Google's. */
        @Bean
        @Primary
        JwtDecoder testGoogleDecoder() throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(GOOGLE_KEY.toRSAPublicKey()).build();
            decoder.setJwtValidator(GoogleConfig.validator("test-client"));
            return decoder;
        }
    }

    @Autowired
    MockMvc mvc;

    @Test
    void newAccountChoosesARoleThenLogsInWithoutOne() throws Exception {
        String token = token("g-1", "new.vendor@example.com", "test-client", ISSUER, true, 3600);

        google(token, null).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ROLE_REQUIRED"));
        google(token, "VENDOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.roles[0]").value("VENDOR"));
        // the role of an existing account does not change
        google(token, "CUSTOMER").andExpect(status().isOk()).andExpect(jsonPath("$.user.roles[0]").value("VENDOR"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new.vendor@example.com\",\"password\":\"anything1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void googleDoesNotTakeOverAPasswordAccount() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Owner","email":"taken@example.com","password":"password123","role":"CUSTOMER"}
                        """))
                .andExpect(status().isCreated());

        google(token("g-2", "taken@example.com", "test-client", ISSUER, true, 3600), "CUSTOMER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    void adminCannotBeCreatedWithGoogle() throws Exception {
        google(token("g-3", "g.admin@example.com", "test-client", ISSUER, true, 3600), "ADMIN")
                .andExpect(status().isBadRequest());
    }

    @Test
    void badTokensAreRejected() throws Exception {
        String email = "bad@example.com";
        for (String token : List.of(
                "not-a-token",
                token("g-4", email, "another-app", ISSUER, true, 3600),
                token("g-4", email, "test-client", "https://evil.example.com", true, 3600),
                token("g-4", email, "test-client", ISSUER, false, 3600),
                token("g-4", email, "test-client", ISSUER, true, -3600))) {
            google(token, "CUSTOMER").andExpect(status().isUnauthorized());
        }
    }

    private ResultActions google(String credential, String role) throws Exception {
        String roleJson = role == null ? "" : ",\"role\":\"" + role + "\"";
        return mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"" + credential + "\"" + roleJson + "}"));
    }

    private static String token(String sub, String email, String audience, String issuer,
            boolean verified, long secondsValid) {
        Instant expires = Instant.now().plusSeconds(secondsValid);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(sub)
                .issuer(issuer)
                .audience(List.of(audience))
                .issuedAt(expires.minusSeconds(7200))
                .expiresAt(expires)
                .claim("email", email)
                .claim("email_verified", verified)
                .claim("name", "Google User")
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(GOOGLE_KEY)))
                .encode(JwtEncoderParameters.from(claims))
                .getTokenValue();
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
