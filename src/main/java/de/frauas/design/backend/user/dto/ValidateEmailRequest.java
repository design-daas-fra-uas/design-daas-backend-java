package de.frauas.design.backend.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for email-verification of a newly registered user account.
 */
public record ValidateEmailRequest(
    @Email @NotBlank @Size(max = 255) String email,
    @NotBlank @Size(max = 64) @JsonProperty("registration_code") String registrationCode
) {
}
