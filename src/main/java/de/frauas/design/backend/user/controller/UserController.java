package de.frauas.design.backend.user.controller;

import de.frauas.design.backend.auth.service.JwtUserResolver;
import de.frauas.design.backend.shared.security.Authorities;
import de.frauas.design.backend.shared.util.LogMasking;
import de.frauas.design.backend.user.dto.CreateUserRequest;
import de.frauas.design.backend.user.dto.PatchUserRequest;
import de.frauas.design.backend.user.dto.ResendCodeRequest;
import de.frauas.design.backend.user.dto.UserDto;
import de.frauas.design.backend.user.dto.ValidateEmailRequest;
import de.frauas.design.backend.user.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for self-service user registration/verification, admin-managed
 * user CRUD, and application-access requests initiated by authenticated users.
 */
@RestController
public class UserController {
    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    private final UserService userService;
    private final JwtUserResolver jwtUserResolver;

    public UserController(UserService userService, JwtUserResolver jwtUserResolver) {
        this.userService = userService;
        this.jwtUserResolver = jwtUserResolver;
    }

    /**
     * Registers a new (unverified) user. The account remains disabled until
     * {@link #validateEmail} succeeds.
     *
     * <p>The endpoint is public for self-registration, but only an admin may assign
     * user groups on creation. Otherwise an anonymous caller could put itself into any
     * group and inherit its permissions and desktops.</p>
     *
     * @param request the new user's details
     * @param authentication the caller's authentication, {@code null} or anonymous for self-registration
     * @return 201 Created with no body, 403 Forbidden if a non-admin caller sends {@code groups}
     */
    @PostMapping("/user")
    public ResponseEntity<Void> createUser(
            @Valid @RequestBody CreateUserRequest request, Authentication authentication) {
        log.info("POST /user — registering new user email={}", LogMasking.maskEmail(request.email()));
        if (request.groups() != null && !request.groups().isEmpty() && !isAdmin(authentication)) {
            log.warn(
                    "POST /user — rejected group assignment by non-admin caller email={}",
                    LogMasking.maskEmail(request.email()));
            throw new AccessDeniedException("Only admins may assign user groups");
        }
        UserDto result = userService.createUser(request);
        log.info("POST /user — user created id={} email={}", result.id(), LogMasking.maskEmail(result.email()));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * Verifies a newly-registered user's email using the one-time registration code
     * sent to them, enabling their account on success.
     *
     * @param request the email and registration code to verify
     * @return 200 OK if verified, 400 Bad Request if the code is missing/incorrect/expired
     */
    @PostMapping("/user/validate_email")
    public ResponseEntity<Void> validateEmail(@Valid @RequestBody ValidateEmailRequest request) {
        log.info("POST /user/validate_email — email={}", LogMasking.maskEmail(request.email()));
        boolean ok = userService.validateEmail(request.email(), request.registrationCode());
        if (ok) {
            log.info(
                    "POST /user/validate_email — email verified successfully email={}",
                    LogMasking.maskEmail(request.email()));
        } else {
            log.warn(
                    "POST /user/validate_email — verification failed email={}",
                    LogMasking.maskEmail(request.email()));
        }
        return ok ? ResponseEntity.ok().build() : ResponseEntity.badRequest().build();
    }

    /**
     * Sends a new registration code to an account whose e-mail is still unverified.
     *
     * <p>Always answers 202 Accepted, whether or not the address belongs to a pending
     * account, so the endpoint cannot be used to enumerate registered users.</p>
     *
     * @param request the e-mail address used at registration
     * @return 202 Accepted
     */
    @PostMapping("/user/resend_code")
    public ResponseEntity<Void> resendCode(@Valid @RequestBody ResendCodeRequest request) {
        log.info("POST /user/resend_code — email={}", LogMasking.maskEmail(request.email()));
        userService.resendRegistrationCode(request.email());
        return ResponseEntity.accepted().build();
    }

    /**
     * GET /users — list users.
     *
     * @return 200 OK with the matching {@link UserDto} list
     */
    @GetMapping("/users")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<List<UserDto>> getAllUsers() {
        log.info("GET /users — listing all users");
        List<UserDto> users = userService.getAllUsers();
        log.debug("GET /users — returning {} users (no pagination)", users.size());
        return ResponseEntity.ok(users);
    }

    /**
     * Looks up a single user (admin-only).
     *
     * @param userId the ID of the user
     * @return 200 OK with the matching {@link UserDto}, or 404 if no such user exists
     */
    @GetMapping("/user/{userId}")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<UserDto> getUserById(@PathVariable Integer userId) {
        log.info("GET /user/{} — fetching user", userId);
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    /**
     * Partially updates a user (admin-only). Fields omitted from {@code request} are
     * left unchanged.
     *
     * @param userId the ID of the user to update
     * @param request the fields to change
     * @return 200 OK with the updated {@link UserDto}
     */
    @PatchMapping("/user/{userId}")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<UserDto> updateUser(
            @PathVariable Integer userId, @Valid @RequestBody PatchUserRequest request) {
        log.info("PATCH /user/{} — updating user", userId);
        UserDto result = userService.updateUser(userId, request);
        log.info("PATCH /user/{} — user updated successfully", userId);
        return ResponseEntity.ok(result);
    }

    /**
     * Re-enables a previously disabled user account (admin-only).
     *
     * @param userId the ID of the user to enable
     * @return 204 No Content
     */
    @PatchMapping("/user/{userId}/enable")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<Void> enableUser(@PathVariable Integer userId) {
        log.info("PATCH /user/{}/enable — enabling user", userId);
        userService.enableUser(userId);
        log.info("PATCH /user/{}/enable — user enabled", userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Disables a user account, preventing further logins (admin-only).
     *
     * @param userId the ID of the user to disable
     * @return 204 No Content
     */
    @PatchMapping("/user/{userId}/disable")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<Void> disableUser(@PathVariable Integer userId) {
        log.info("PATCH /user/{}/disable — disabling user", userId);
        userService.disableUser(userId);
        log.info("PATCH /user/{}/disable — user disabled", userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Permanently deletes a user account (admin-only) and e-mails the user about it.
     *
     * @param userId the ID of the user to delete
     * @return 204 No Content, or 404 if no such user exists
     */
    @DeleteMapping("/user/{userId}")
    @PreAuthorize(Authorities.IS_ADMIN)
    public ResponseEntity<Void> deleteUser(@PathVariable Integer userId) {
        log.info("DELETE /user/{} — deleting user", userId);
        userService.deleteUser(userId);
        log.info("DELETE /user/{} — user deleted", userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Requests access to an application on behalf of the currently authenticated user,
     * triggering a notification email to the administrators.
     *
     * @param application the application identifier being requested
     * @param isoCode an ISO country/locale code; validated, but currently not used
     * @param jwt the caller's authenticated JWT, used to resolve the requesting user ID
     * @return 200 OK once the notification e-mail has been queued (it is sent after the
     *     transaction commits; nothing is stored in the database)
     */
    @PostMapping("/user/request-application/{application}/{isoCode}")
    @PreAuthorize(Authorities.IS_ANY_USER)
    public ResponseEntity<Void> requestApplication(
            @PathVariable @Pattern(regexp = "[\\w .-]{1,100}", message = "invalid application name") String application,
            @PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{1,10}", message = "invalid ISO code") String isoCode,
            @AuthenticationPrincipal Jwt jwt) {
        Integer userId = jwtUserResolver.resolveFromAuthenticatedJwt(jwt);
        log.info("POST /user/request-application/{}/{} — userId={}", application, isoCode, userId);
        userService.requestApplication(userId, application);
        log.info(
                "POST /user/request-application — application request email sent userId={} app={}",
                userId,
                application);
        return ResponseEntity.ok().build();
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> Authorities.SCOPE_ADMIN.equals(a.getAuthority()));
    }
}
