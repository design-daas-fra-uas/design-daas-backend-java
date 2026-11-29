package de.frauas.design.backend.auth.controller;

import de.frauas.design.backend.auth.dto.SessionInfoDto;
import de.frauas.design.backend.auth.exception.SessionEndpoint;
import de.frauas.design.backend.auth.exception.SessionException;
import de.frauas.design.backend.auth.exception.SessionExceptionHandler;
import de.frauas.design.backend.auth.service.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Session-introspection endpoint at {@code GET /oauth2/user/session}, typically used by
 * a frontend to fetch "who am I" details for the currently authenticated user.
 *
 * <p>This controller is intentionally thin: all validation logic (revocation check,
 * user lookup, enabled check, scope parsing) lives in {@link SessionService}, which
 * throws a {@link SessionException} subtype on failure. Those are mapped to HTTP
 * responses by {@link SessionExceptionHandler}, not here, so this class has no
 * knowledge of error-response shapes at all.</p>
 */
@RestController
@SessionEndpoint
public class OAuth2SessionController {
    private static final Logger log = LoggerFactory.getLogger(OAuth2SessionController.class);

    private final SessionService sessionService;

    public OAuth2SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    /**
     * Returns a minimal summary of the currently authenticated user's session.
     *
     * @param jwt the caller's authenticated JWT, injected by Spring Security
     * @return the current user's id and display name
     */
    @GetMapping("/oauth2/user/session")
    public ResponseEntity<SessionInfoDto> session(@AuthenticationPrincipal Jwt jwt) {
        log.info("GET /oauth2/user/session — checking session for sub={}", jwt != null ? jwt.getSubject() : null);
        SessionInfoDto session = sessionService.getSession(jwt);
        return ResponseEntity.ok(session);
    }
}
