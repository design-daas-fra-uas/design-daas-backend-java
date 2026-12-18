package de.frauas.design.backend.integration;

import com.jayway.jsonpath.JsonPath;
import de.frauas.design.backend.auth.service.TokenHasher;
import de.frauas.design.backend.auth.repository.AccessTokenRepository;
import de.frauas.design.backend.auth.repository.LoginAttemptRepository;
import de.frauas.design.backend.auth.repository.RefreshTokenRepository;
import de.frauas.design.backend.user.model.User;
import de.frauas.design.backend.user.repository.UserRepository;
import de.frauas.design.backend.user.service.UserService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import static de.frauas.design.backend.integration.MockJwt.adminJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end regression tests for the lockout persistence, logout/revocation and
 * MVC error-mapping fixes.
 */
@DisplayName("Auth hardening integration")
class AuthHardeningIntegrationTest extends BaseIntegrationTest {

    private static final String PASSWORD = "Hardening1!";
    private static final String LOCK_EMAIL = "lockout.test@example.com";
    private static final String LOGOUT_EMAIL = "logout.test@example.com";
    private static final String DISABLE_EMAIL = "disable.test@example.com";
    private static final String REUSE_EMAIL = "reuse.test@example.com";
    private static final String PARALLEL_EMAIL = "parallel.test@example.com";

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    UserService userService;

    @Autowired
    AccessTokenRepository accessTokenRepository;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Autowired
    LoginAttemptRepository loginAttemptRepository;

    @BeforeAll
    void createUsers() {
        for (String email : new String[] {LOCK_EMAIL, LOGOUT_EMAIL, DISABLE_EMAIL, REUSE_EMAIL, PARALLEL_EMAIL}) {
            userRepository.findByEmail(email).ifPresent(userRepository::delete);
            User user = new User();
            user.setName("Hardening Tester");
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(PASSWORD));
            user.setEnabled(true);
            userRepository.save(user);
        }
    }

    @AfterAll
    void cleanup() {
        for (String email : new String[] {LOCK_EMAIL, LOGOUT_EMAIL, DISABLE_EMAIL, REUSE_EMAIL, PARALLEL_EMAIL}) {
            userRepository.findByEmail(email).ifPresent(u -> {
                deleteTokensOf(u.getId());
                userRepository.deleteById(u.getId());
            });
        }
    }

    private String login(String email, String password) throws Exception {
        return mockMvc.perform(post("/oauth2/user/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("username", email)
                        .param("password", password))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static final String ATTACKER_IP = "198.51.100.9";
    private static final String OWNER_IP = "203.0.113.20";

    private org.springframework.test.web.servlet.ResultActions loginFrom(String ip, String email, String password)
            throws Exception {
        return mockMvc.perform(post("/oauth2/user/token")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "password")
                .param("username", email)
                .param("password", password));
    }

    @Test
    @DisplayName("5 failures lock the account for that address only: the owner can still log in")
    void failedLogins_lockOnlyTheAddressThatFailed() throws Exception {
        for (int i = 0; i < 5; i++) {
            loginFrom(ATTACKER_IP, LOCK_EMAIL, "Wrong-password1").andExpect(status().isUnauthorized());
        }

        // the attacker is locked out, even with the right password
        loginFrom(ATTACKER_IP, LOCK_EMAIL, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("account_locked"));

        // the owner, from another address, is not (the lock is no denial of service)
        loginFrom(OWNER_IP, LOCK_EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("parallel failed logins are all counted and lock the address")
    void parallelFailures_areAllCounted() throws Exception {
        int attempts = 5;
        var pool = java.util.concurrent.Executors.newFixedThreadPool(attempts);
        var start = new java.util.concurrent.CountDownLatch(1);
        var results = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
        for (int i = 0; i < attempts; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return loginFrom("198.51.100.77", PARALLEL_EMAIL, "Wrong-password1")
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }
        start.countDown();
        for (var result : results) {
            assertThat(result.get()).isEqualTo(401);
        }
        pool.shutdown();

        var counter = loginAttemptRepository
                .findBySubjectHashAndClientIp(TokenHasher.sha256(PARALLEL_EMAIL), "198.51.100.77")
                .orElseThrow();
        assertThat(counter.getFailures()).isEqualTo(attempts);
        assertThat(counter.getLockedUntil()).isNotNull();
    }

    @Test
    @DisplayName("an unknown e-mail is counted and locked like a known one")
    void unknownEmail_isLockedLikeAKnownOne() throws Exception {
        for (int i = 0; i < 5; i++) {
            loginFrom("198.51.100.88", "nobody@example.com", "Wrong-password1").andExpect(status().isUnauthorized());
        }
        loginFrom("198.51.100.88", "nobody@example.com", "Wrong-password1")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("account_locked"));
    }

    @Test
    @DisplayName("a successful login clears the failures of that address")
    void successfulLogin_clearsTheFailures() throws Exception {
        for (int i = 0; i < 3; i++) {
            loginFrom("198.51.100.55", LOGOUT_EMAIL, "Wrong-password1").andExpect(status().isUnauthorized());
        }
        loginFrom("198.51.100.55", LOGOUT_EMAIL, PASSWORD).andExpect(status().isOk());

        assertThat(loginAttemptRepository.findBySubjectHashAndClientIp(
                        TokenHasher.sha256(LOGOUT_EMAIL), "198.51.100.55"))
                .isEmpty();
    }

    @Test
    @DisplayName("logout revokes the access token and the refresh token")
    void logout_revokesTokens() throws Exception {
        String body = login(LOGOUT_EMAIL, PASSWORD);
        String accessToken = JsonPath.read(body, "$.access_token");
        String refreshToken = JsonPath.read(body, "$.refresh_token");

        mockMvc.perform(get("/oauth2/user/session").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/oauth2/user/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .param("refresh_token", refreshToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/oauth2/user/session").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/oauth2/user/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("refresh_token", refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
    }

    @Test
    @DisplayName("logout without authentication is rejected")
    void logout_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/oauth2/user/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("disabling a user revokes all of their tokens")
    void disableUser_revokesAllTokens() throws Exception {
        String body = login(DISABLE_EMAIL, PASSWORD);
        String refreshToken = JsonPath.read(body, "$.refresh_token");
        Integer userId = userRepository.findByEmail(DISABLE_EMAIL).orElseThrow().getId();

        userService.disableUser(userId);

        assertThat(refreshTokenRepository.findAll())
                .filteredOn(t -> t.getTokenHash().equals(TokenHasher.sha256(refreshToken)))
                .singleElement()
                .satisfies(t -> assertThat(t.isRevoked()).isTrue());
    }

    private int refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/oauth2/user/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("refresh_token", refreshToken))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("a rotated refresh token used again revokes the whole family")
    void reusedRefreshToken_revokesTheFamily() throws Exception {
        String first = JsonPath.read(login(REUSE_EMAIL, PASSWORD), "$.refresh_token");
        String second = JsonPath.read(
                mockMvc.perform(post("/oauth2/user/token")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("grant_type", "refresh_token")
                                .param("refresh_token", first))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.refresh_token");

        // The stored value is a hash, not the token
        assertThat(refreshTokenRepository.findAll())
                .extracting(t -> t.getTokenHash())
                .contains(TokenHasher.sha256(first), TokenHasher.sha256(second))
                .doesNotContain(first, second);

        // The old token was rotated long ago (move the rotation out of the parallel-use window)
        var old = refreshTokenRepository.findAll().stream()
                .filter(t -> t.getTokenHash().equals(TokenHasher.sha256(first)))
                .findFirst()
                .orElseThrow();
        old.setRevokedAt(old.getRevokedAt().minusSeconds(3600));
        refreshTokenRepository.save(old);

        assertThat(refresh(first)).isEqualTo(401);
        // the copy was used: the new token of the same login stops working too
        assertThat(refresh(second)).isEqualTo(401);
    }

    @Test
    @DisplayName("malformed JSON body returns 400, not 500")
    void malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/user").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("missing required request parameter returns 400, not 500")
    void missingParameter_returns400() throws Exception {
        mockMvc.perform(post("/oauth2/user/token").contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("unsupported HTTP method returns 405, not 500")
    void unsupportedMethod_returns405() throws Exception {
        mockMvc.perform(put("/users").with(adminJwt(1))).andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("type mismatch in a path variable returns 400, not 500")
    void pathVariableTypeMismatch_returns400() throws Exception {
        mockMvc.perform(get("/desktop/not-a-number").with(adminJwt(1))).andExpect(status().isBadRequest());
    }
}
