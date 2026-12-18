package de.frauas.design.backend.permission.dto;

import de.frauas.design.backend.permission.model.Endpoint;
import de.frauas.design.backend.permission.model.EndpointGroup;

import java.util.List;

/** Response payload for endpoint-group endpoints: a named set of endpoints one rule can target. */
public record EndpointGroupDto(Integer id, String name, String description, List<Integer> endpointIds) {
    /** Maps an {@link EndpointGroup} entity to its API representation. */
    public static EndpointGroupDto from(EndpointGroup group) {
        return new EndpointGroupDto(group.getId(), group.getName(), group.getDescription(), group.getEndpoints().stream().map(Endpoint::getId).toList());
    }
}
