package de.frauas.design.backend.permission.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial-update request for PATCH /endpoint_group/{id}.
 * All fields are optional — a {@code null} value means "do not change".
 *
 * <p>A non-null {@code endpointIds} replaces the group's endpoints entirely.</p>
 */
public record EndpointGroupPatchRequest(
    @Size(min = 1, max = 255, message = "name must be between 1 and 255 characters") String name,
    @Size(max = 255) String description,
    List<Integer> endpointIds
) {
}
