package de.frauas.design.backend.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for {@code POST /user/resend_code}.
 */
public record ResendCodeRequest(
    @Email @NotBlank @Size(max = 255) String email
) {
}
