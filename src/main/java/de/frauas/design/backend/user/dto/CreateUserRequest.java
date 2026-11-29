package de.frauas.design.backend.user.dto;

import de.frauas.design.backend.shared.util.PasswordPolicy;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request payload for registering a regular user account.
 *
 * @param groups optional: assign the user to these UserGroup IDs on creation (admin callers only, see UserController)
 */
public record CreateUserRequest(
    @NotBlank @Size(max = 255) String name,
    @Email @NotBlank @Size(max = 255) String email,
    @NotBlank @Pattern(regexp = PasswordPolicy.PASSWORD_REGEX, message = PasswordPolicy.MESSAGE) String password,
    List<Integer> groups
) {
}
