package de.frauas.design.backend.desktop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request DTO for POST /desktop_group. */
public record DesktopGroupCreateRequest(
    @NotBlank @Size(max = 255) String description
) {
}
