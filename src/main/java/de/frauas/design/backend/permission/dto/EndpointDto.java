package de.frauas.design.backend.permission.dto;

import de.frauas.design.backend.permission.model.Endpoint;

/** Response payload for endpoint endpoints: one design-daas function that rules can target. */
public record EndpointDto(Integer id, String functionName, String description) {
    /** Maps an {@link Endpoint} entity to its API representation. */
    public static EndpointDto from(Endpoint endpoint) {
        return new EndpointDto(endpoint.getId(), endpoint.getFunctionName(), endpoint.getDescription());
    }
}
