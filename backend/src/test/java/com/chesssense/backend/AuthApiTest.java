package com.chesssense.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.entity.Role;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.repository.UserRepository;
import com.chesssense.backend.security.JwtProperties;
import com.chesssense.backend.security.TokenService;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Registration, login, token validation, authorization and per-user data isolation. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuthApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired WebApplicationContext wac;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired TokenService tokens;
    @Autowired JwtEncoder encoder;
    @Autowired JwtProperties jwtProperties;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------ helpers

    private static String registerJson(String username, String email, String password) {
        return "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(username, email, password);
    }

    /** Registers through the API and returns the access token. */
    private String register(String username) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(username, username + "@example.com", "long-enough-password")))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String uniqueName() {
        return "user" + SEQ.incrementAndGet() + "x" + System.nanoTime() % 100000;
    }

    private String token(Instant issuedAt, Instant expiresAt, String audience) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(jwtProperties.issuer())
            .audience(List.of(audience))
            .subject("1")
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("roles", List.of("PLAYER"))
            .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    }

    // ------------------------------------------------------------ registration and login

    @Test
    void registerHashesThePasswordAndReturnsAUsableToken() throws Exception {
        String name = uniqueName();
        String token = register(name);

        User stored = users.findByEmailIgnoreCase(name + "@example.com").orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo("long-enough-password").startsWith("$2");
        assertThat(passwordEncoder.matches("long-enough-password", stored.getPasswordHash())).isTrue();
        assertThat(stored.getRole()).isEqualTo(Role.PLAYER);

        mvc.perform(get("/api/auth/me").header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(name))
            .andExpect(jsonPath("$.role").value("PLAYER"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void duplicateEmailOrUsernameIsRejected() throws Exception {
        String name = uniqueName();
        register(name);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(name + "b", name.toUpperCase() + "@example.com", "long-enough-password")))
            .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(name.toUpperCase(), name + "b@example.com", "long-enough-password")))
            .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationIsRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("ok_name", "not-an-email", "short")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void loginWithCorrectAndWrongPassword() throws Exception {
        String name = uniqueName();
        register(name);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + name + "@example.com\",\"password\":\"long-enough-password\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + name + "@example.com\",\"password\":\"wrong-password\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@example.com\",\"password\":\"wrong-password\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordCanBeChangedWithTheCurrentPassword() throws Exception {
        String name = uniqueName();
        String token = register(name);
        mvc.perform(put("/api/auth/me/password").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"another-long-password\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(put("/api/auth/me/password").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"long-enough-password\",\"newPassword\":\"another-long-password\"}"))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + name + "@example.com\",\"password\":\"another-long-password\"}"))
            .andExpect(status().isOk());
    }

    // ------------------------------------------------------------ token validation

    @Test
    void protectedEndpointsRequireAToken() throws Exception {
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/positions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedExpiredOrForeignAudienceTokensAreRejected() throws Exception {
        String token = register(uniqueName());
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(tampered)))
            .andExpect(status().isUnauthorized());

        Instant past = Instant.now().minusSeconds(7200);
        mvc.perform(get("/api/auth/me").header("Authorization",
                bearer(token(past, past.plusSeconds(60), jwtProperties.audience()))))
            .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/auth/me").header("Authorization",
                bearer(token(Instant.now(), Instant.now().plusSeconds(600), "someone-else"))))
            .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------ authorization and ownership

    @Test
    void playersCannotUseAdministrationEndpoints() throws Exception {
        String token = register(uniqueName());
        mvc.perform(get("/api/admin/positions").header("Authorization", bearer(token)))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/categories").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Nope\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void administratorsCanUseAdministrationEndpoints() throws Exception {
        User admin = new User();
        String name = uniqueName();
        admin.setUsername(name);
        admin.setEmail(name + "@example.com");
        admin.setPasswordHash(passwordEncoder.encode("long-enough-password"));
        admin.setRole(Role.ADMIN);
        users.saveAndFlush(admin);
        String token = tokens.issue(admin).value();

        mvc.perform(get("/api/admin/positions").header("Authorization", bearer(token)))
            .andExpect(status().isOk());
    }

    @Test
    void aPlayerCannotSeeOrAnswerAnotherPlayersSession() throws Exception {
        String alice = register(uniqueName());
        String bob = register(uniqueName());

        // Alice needs a session: give the pool one position in a private category
        User admin = new User();
        String adminName = uniqueName();
        admin.setUsername(adminName);
        admin.setEmail(adminName + "@example.com");
        admin.setPasswordHash("unused");
        admin.setRole(Role.ADMIN);
        String adminToken = tokens.issue(users.saveAndFlush(admin)).value();
        String categoryBody = mvc.perform(post("/api/admin/categories").header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Own" + SEQ.incrementAndGet() + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int categoryId = JsonPath.read(categoryBody, "$.id");
        mvc.perform(post("/api/admin/positions").header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON).content("""
                    {"fen":"8/8/8/8/8/8/8/K6k w - - %d 1","difficulty":"EASY","gamePhase":"ENDGAME",
                     "correctVerdict":"EQUAL","explanation":"Bare kings.","categoryIds":[%d],
                     "referenceLines":[{"moves":["a1a2"]}]}
                    """.formatted(SEQ.incrementAndGet(), categoryId)))
            .andExpect(status().isCreated());

        String sessionBody = mvc.perform(post("/api/sessions").header("Authorization", bearer(alice))
                .contentType(MediaType.APPLICATION_JSON).content("{\"categoryIds\":[" + categoryId + "],\"count\":1}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int sessionId = JsonPath.read(sessionBody, "$.id");
        String positionBody = mvc.perform(get("/api/sessions/{id}/positions/0", sessionId)
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int sessionPositionId = JsonPath.read(positionBody, "$.sessionPositionId");

        // Bob sees nothing of it: same 404 as for a missing id
        mvc.perform(get("/api/sessions/{id}", sessionId).header("Authorization", bearer(bob)))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/sessions/{id}/evaluations", sessionId).header("Authorization", bearer(bob)))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/sessions/{id}/positions/0", sessionId).header("Authorization", bearer(bob)))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/session-positions/{id}/evaluation", sessionPositionId)
                .header("Authorization", bearer(bob)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"verdict\":\"EQUAL\",\"confidence\":70}"))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/sessions").header("Authorization", bearer(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // Alice can answer it
        mvc.perform(post("/api/session-positions/{id}/evaluation", sessionPositionId)
                .header("Authorization", bearer(alice)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"verdict\":\"EQUAL\",\"confidence\":70}"))
            .andExpect(status().isCreated());
    }

    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
