package de.frauas.design.backend.desktop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request DTO for POST /desktop.
 * The Frontend sends { "description": "...", "groups": [{ "description": "..." }] }.
 * Each entry in {@code groups} creates a new desktop group with that description, which
 * must be unique.
 */
public record DesktopCreateRequest(
    @NotBlank @Size(max = 255) String description,
    /** Optional — cascade-create desktop subgroups on creation. */
    List<@Valid SubGroupRequest> groups
) {

    /** A desktop subgroup to be created alongside the parent desktop. */
    public record SubGroupRequest(@NotBlank @Size(max = 255) String description) {}
}
