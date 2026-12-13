package lk.eventora.backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import lk.eventora.backend.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER", "PLANNER", "VENDOR"})
    void eachRoleCanRegisterLogInAndReadItsProfile(String role) throws Exception {
        String email = role.toLowerCase() + "@example.com";
        register(email, role).andExpect(status().isCreated()).andExpect(jsonPath("$.user.roles[0]").value(role));

        String body = postJson("/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"password123\"}".formatted(email.toUpperCase()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String access = JsonPath.read(body, "$.accessToken");
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String refresh = JsonPath.read(body, "$.refreshToken");
        postJson("/api/v1/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(refresh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // a refresh token is not an access token, and the reverse
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
        postJson("/api/v1/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(access))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/v1/me"));
    }

    @Test
    void customerCannotUseAdminEndpoints() throws Exception {
        String body = register("notadmin@example.com", "CUSTOMER")
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/v1/admin/verifications").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        register("twice@example.com", "CUSTOMER").andExpect(status().isCreated());
        register("Twice@Example.com", "VENDOR").andExpect(status().isConflict());
    }

    @Test
    void adminCannotSelfRegister() throws Exception {
        register("boss@example.com", "ADMIN").andExpect(status().isBadRequest());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        register("wrong@example.com", "CUSTOMER");
        postJson("/api/v1/auth/login", "{\"email\":\"wrong@example.com\",\"password\":\"nope-nope\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidFieldsAreReported() throws Exception {
        postJson("/api/v1/auth/register", "{\"email\":\"bad\",\"password\":\"1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.role").exists());
    }

    private ResultActions register(String email, String role) throws Exception {
        return postJson("/api/v1/auth/register", """
                {"fullName":"Test User","email":"%s","phone":"0771234567","password":"password123","role":"%s"}
                """.formatted(email, role));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
