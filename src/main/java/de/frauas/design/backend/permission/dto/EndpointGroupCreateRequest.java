package de.frauas.design.backend.permission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Request DTO for POST /endpoint_group. {@code endpointIds} may be omitted for an empty group. */
public record EndpointGroupCreateRequest(
    @NotBlank @Size(max = 255) String name,
    @Size(max = 255) String description,
    List<Integer> endpointIds
) {
}
