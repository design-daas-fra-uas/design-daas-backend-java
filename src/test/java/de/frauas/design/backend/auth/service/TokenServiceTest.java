package de.frauas.design.backend.auth.service;

import de.frauas.design.backend.auth.dto.GrantRequest;
import de.frauas.design.backend.auth.dto.TokenResponseDto;
import de.frauas.design.backend.auth.exception.AccountDisabledException;
import de.frauas.design.backend.auth.exception.AccountLockedException;
import de.frauas.design.backend.auth.exception.ExpiredRefreshTokenException;
import de.frauas.design.backend.auth.exception.InvalidCredentialsException;
import de.frauas.design.backend.auth.exception.InvalidRefreshTokenException;
import de.frauas.design.backend.auth.exception.InvalidRequestException;
import de.frauas.design.backend.auth.exception.InvalidScopeException;
import de.frauas.design.backend.auth.exception.RefreshTokenUserInvalidException;
import de.frauas.design.backend.auth.model.AccessTokenEntity;
import de.frauas.design.backend.auth.model.RefreshTokenEntity;
import de.frauas.design.backend.auth.repository.AccessTokenRepository;
import de.frauas.design.backend.auth.repository.RefreshTokenRepository;
import de.frauas.design.backend.user.model.Admin;
import de.frauas.design.backend.user.model.User;
import de.frauas.design.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Optional;

import static java.time.Clock.systemUTC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenService")
class TokenServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String PASSWORD = "correct-password";
    private static final String HASH = "$2a$10$hashedvalue";
    private static final String DUMMY_HASH = "$2a$12$dummyhashvalue";

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    JwtEncoder jwtEncoder;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @Mock
    AccessTokenRepository accessTokenRepository;

    @Mock
    Jwt encodedJwt;

    @Mock
    AccountLockoutService accountLockoutService;

    static final String IP = "203.0.113.7";

    TokenService tokenService;

    @BeforeEach
    void setUp() {
        ScopeResolver scopeResolver = new ScopeResolver();
        TokenIssuer tokenIssuer = new TokenIssuer(
                jwtEncoder,
                refreshTokenRepository,
                accessTokenRepository,
                systemUTC(),
                "http://localhost:8080",
                3600L,
                30L);

        tokenService = new TokenService(
                userRepository,
                passwordEncoder,
                refreshTokenRepository,
                accountLockoutService,
                scopeResolver,
                tokenIssuer,
                systemUTC());
    }

    private User user() {
        User u = new User();
        u.setId(1);
        u.setEmail(EMAIL);
        u.setName("Test User");
        u.setPassword(HASH);
        u.setEnabled(true);
        return u;
    }

    private void stubEncoder() {
        lenient().when(encodedJwt.getTokenValue()).thenReturn("signed.jwt.token");
        lenient().when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(encodedJwt);
    }

    // -------------------------------------------------------------------------
    // Password grant
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("passwordGrant")
    class PasswordGrant {

        @Test
        @DisplayName("throws InvalidRequestException(400) when username or password is missing")
        void missingCredentials_returnsBadRequest() {
            assertThatThrownBy(() -> tokenService.passwordGrant(null, PASSWORD, "", IP))
                    .isInstanceOf(InvalidRequestException.class)
                    .extracting(ex -> ((InvalidRequestException) ex).getStatus())
                    .isEqualTo(400);
            assertThatThrownBy(() -> tokenService.passwordGrant("   ", PASSWORD, "", IP))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, "   ", "", IP))
                    .isInstanceOf(InvalidRequestException.class);
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("throws InvalidCredentialsException(401) and still checks BCrypt (SEC-H4) when user is unknown")
        void unknownUser_returnsUnauthorizedAndRunsDummyHash() {
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
            when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "", IP))
                    .isInstanceOf(InvalidCredentialsException.class)
                    .extracting(ex -> ((InvalidCredentialsException) ex).getStatus())
                    .isEqualTo(401);
            // SEC-H4: BCrypt must still run against the dummy hash to avoid timing-based enumeration.
            // The dummy hash comes from the configured encoder, so it has the same cost as real hashes.
            verify(passwordEncoder).matches(PASSWORD, DUMMY_HASH);
        }

        @Test
        @DisplayName("throws AccountLockedException(429) when the account is locked for this address")
        void lockedAccount_returnsTooManyRequests() {
            doThrow(new AccountLockedException()).when(accountLockoutService).assertNotLocked(EMAIL, IP);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "", IP))
                    .isInstanceOf(AccountLockedException.class)
                    .extracting(ex -> ((AccountLockedException) ex).getStatus())
                    .isEqualTo(429);
            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("a wrong password is counted for the account and the address and throws 401")
        void wrongPassword_isCounted() {
            User user = user();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(false);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "", IP))
                    .isInstanceOf(InvalidCredentialsException.class);
            verify(accountLockoutService).recordFailedAttempt(EMAIL, IP);
        }

        @Test
        @DisplayName("an unknown e-mail is counted too, so a lock does not tell whether the account exists")
        void unknownUser_isCounted() {
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
            when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "", IP))
                    .isInstanceOf(InvalidCredentialsException.class);
            verify(accountLockoutService).recordFailedAttempt(EMAIL, IP);
        }

        @Test
        @DisplayName("throws AccountDisabledException(401) when user is disabled")
        void disabledUser_returnsUnauthorized() {
            User user = user();
            user.setEnabled(false);
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "", IP))
                    .isInstanceOf(AccountDisabledException.class)
                    .extracting(ex -> ((AccountDisabledException) ex).getError())
                    .isEqualTo("invalid_grant");
        }

        @Test
        @DisplayName("throws InvalidScopeException(400) when requested scope exceeds the user's authorized scopes")
        void scopeEscalation_returnsInvalidScope() {
            User user = user();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            assertThatThrownBy(() -> tokenService.passwordGrant(EMAIL, PASSWORD, "admin", IP))
                    .isInstanceOf(InvalidScopeException.class)
                    .extracting(ex -> ((InvalidScopeException) ex).getError())
                    .isEqualTo("invalid_scope");
        }

        @Test
        @DisplayName("admin user requesting admin scope succeeds")
        void adminScope_allowedForAdminUser() {
            Admin admin = new Admin();
            admin.setId(2);
            admin.setEmail("admin@example.com");
            admin.setName("Admin User");
            admin.setPassword(HASH);
            admin.setEnabled(true);
            stubEncoder();
            when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            TokenResponseDto result = tokenService.passwordGrant("admin@example.com", PASSWORD, "admin", IP);

            assertThat(result.scope()).isEqualTo("admin");
            verify(accessTokenRepository).save(any(AccessTokenEntity.class));
            verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
        }

        @Test
        @DisplayName("successful login clears the failures of this account and address")
        void successfulLogin_resetsLockoutState() {
            User user = user();
            stubEncoder();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            tokenService.passwordGrant(EMAIL, PASSWORD, "", IP);

            verify(accountLockoutService).resetOnSuccess(EMAIL, IP);
        }

        @Test
        @DisplayName("default scope (no scope requested) grants the user's primary role scope")
        void noScopeRequested_defaultsToRoleScope() {
            User user = user();
            stubEncoder();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            TokenResponseDto result = tokenService.passwordGrant(EMAIL, PASSWORD, "", IP);

            assertThat(result.scope()).isEqualTo("user");
        }

        @Test
        @DisplayName("persists the issued access token with its jti and the new refresh token")
        void success_persistsAccessAndRefreshTokens() {
            User user = user();
            stubEncoder();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            ArgumentCaptor<AccessTokenEntity> atCaptor = ArgumentCaptor.forClass(AccessTokenEntity.class);
            tokenService.passwordGrant(EMAIL, PASSWORD, "", IP);

            verify(accessTokenRepository).save(atCaptor.capture());
            assertThat(atCaptor.getValue().getJti()).isNotBlank();
            assertThat(atCaptor.getValue().getUserId()).isEqualTo(1);
            verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
        }
    }

    // -------------------------------------------------------------------------
    // Refresh-token grant
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("refreshGrant")
    class RefreshGrant {

        @Test
        @DisplayName("throws InvalidRequestException(400) when refresh_token is missing")
        void missingToken_returnsBadRequest() {
            assertThatThrownBy(() -> tokenService.refreshGrant(null))
                    .isInstanceOf(InvalidRequestException.class)
                    .extracting(ex -> ((InvalidRequestException) ex).getStatus())
                    .isEqualTo(400);
            assertThatThrownBy(() -> tokenService.refreshGrant("   ")).isInstanceOf(InvalidRequestException.class);
            verifyNoInteractions(refreshTokenRepository);
        }

        @Test
        @DisplayName("throws InvalidRefreshTokenException(401) when refresh token is unknown or already revoked")
        void unknownToken_returnsUnauthorized() {
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("bad-token"))).thenReturn(Optional.empty());

            assertThatThrownBy(() -> tokenService.refreshGrant("bad-token"))
                    .isInstanceOf(InvalidRefreshTokenException.class)
                    .extracting(ex -> ((InvalidRefreshTokenException) ex).getError())
                    .isEqualTo("invalid_grant");
        }

        @Test
        @DisplayName("deletes and rejects an expired refresh token")
        void expiredToken_isDeletedAndRejected() {
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("expired-token"));
            rt.setUserId(1);
            rt.setExpiresAt(Instant.now().minusSeconds(60));
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("expired-token"))).thenReturn(Optional.of(rt));

            assertThatThrownBy(() -> tokenService.refreshGrant("expired-token"))
                    .isInstanceOf(ExpiredRefreshTokenException.class);
            verify(refreshTokenRepository).delete(rt);
        }

        @Test
        @DisplayName("deletes and rejects a token whose user is disabled")
        void disabledUser_isRejected() {
            User user = user();
            user.setEnabled(false);
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("valid-token"));
            rt.setUserId(1);
            rt.setExpiresAt(Instant.now().plusSeconds(60));
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("valid-token"))).thenReturn(Optional.of(rt));
            when(userRepository.findById(1)).thenReturn(Optional.of(user));

            assertThatThrownBy(() -> tokenService.refreshGrant("valid-token"))
                    .isInstanceOf(RefreshTokenUserInvalidException.class);
            verify(refreshTokenRepository).delete(rt);
        }

        @Test
        @DisplayName("a rotated token used again revokes the whole family")
        void reusedToken_revokesTheFamily() {
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("old-token"));
            rt.setFamilyId("family-1");
            rt.setUserId(1);
            rt.setRevoked(true);
            rt.setRevokedAt(Instant.now().minusSeconds(3600));
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("old-token")))
                    .thenReturn(Optional.of(rt));

            assertThatThrownBy(() -> tokenService.refreshGrant("old-token"))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            verify(refreshTokenRepository).revokeFamily(eq("family-1"), any(Instant.class));
        }

        @Test
        @DisplayName("a parallel request with a token rotated a moment ago is rejected without revoking the family")
        void parallelUse_doesNotRevokeTheFamily() {
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("old-token"));
            rt.setFamilyId("family-1");
            rt.setUserId(1);
            rt.setRevoked(true);
            rt.setRevokedAt(Instant.now().minusSeconds(2));
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("old-token")))
                    .thenReturn(Optional.of(rt));

            assertThatThrownBy(() -> tokenService.refreshGrant("old-token"))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            verify(refreshTokenRepository, never()).revokeFamily(any(), any());
        }

        @Test
        @DisplayName("the new refresh token stays in the family of the old one")
        void rotation_keepsTheFamily() {
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("valid-token"));
            rt.setFamilyId("family-1");
            rt.setUserId(1);
            rt.setScope("user");
            rt.setExpiresAt(Instant.now().plusSeconds(60));
            stubEncoder();
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("valid-token")))
                    .thenReturn(Optional.of(rt));
            when(userRepository.findById(1)).thenReturn(Optional.of(user()));

            tokenService.refreshGrant("valid-token");

            ArgumentCaptor<RefreshTokenEntity> saved = ArgumentCaptor.forClass(RefreshTokenEntity.class);
            verify(refreshTokenRepository, atLeastOnce()).save(saved.capture());
            assertThat(saved.getAllValues()).extracting(RefreshTokenEntity::getFamilyId).containsOnly("family-1");
        }

        @Test
        @DisplayName("rotates the refresh token and issues a new access token on success")
        void success_rotatesTokenAndIssuesNewAccessToken() {
            User user = user();
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("valid-token"));
            rt.setUserId(1);
            rt.setScope("user");
            rt.setExpiresAt(Instant.now().plusSeconds(60));
            stubEncoder();
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("valid-token"))).thenReturn(Optional.of(rt));
            when(userRepository.findById(1)).thenReturn(Optional.of(user));

            TokenResponseDto result = tokenService.refreshGrant("valid-token");

            assertThat(result.refreshToken()).isNotEqualTo("valid-token");
            assertThat(rt.isRevoked()).isTrue();
            verify(refreshTokenRepository).save(rt);
        }
    }

    // -------------------------------------------------------------------------
    // grantToken dispatch
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("grantToken")
    class GrantToken {

        @Test
        @DisplayName("dispatches a PasswordGrantRequest to passwordGrant")
        void passwordGrantRequest_dispatchesToPasswordGrant() {
            User user = user();
            stubEncoder();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);

            TokenResponseDto result = tokenService.grantToken(GrantRequest.of("password", EMAIL, PASSWORD, null, ""), IP);

            assertThat(result.scope()).isEqualTo("user");
        }

        @Test
        @DisplayName("dispatches a RefreshGrantRequest to refreshGrant")
        void refreshGrantRequest_dispatchesToRefreshGrant() {
            User user = user();
            RefreshTokenEntity rt = new RefreshTokenEntity();
            rt.setTokenHash(TokenHasher.sha256("valid-token"));
            rt.setUserId(1);
            rt.setScope("user");
            rt.setExpiresAt(Instant.now().plusSeconds(60));
            stubEncoder();
            when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256("valid-token"))).thenReturn(Optional.of(rt));
            when(userRepository.findById(1)).thenReturn(Optional.of(user));

            TokenResponseDto result =
                    tokenService.grantToken(GrantRequest.of("refresh_token", null, null, "valid-token", null), IP);

            assertThat(result.refreshToken()).isNotEqualTo("valid-token");
        }

        @Test
        @DisplayName("is transactional so refresh-token locking also works through controller dispatch")
        void grantToken_isTransactional() throws NoSuchMethodException {
            Method method = TokenService.class.getMethod("grantToken", GrantRequest.class, String.class);

            assertThat(method.isAnnotationPresent(Transactional.class)).isTrue();
        }
    }
}
