package de.frauas.design.backend.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.frauas.design.backend.user.model.UserGroup;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request/response payload for {@code UserGroup} CRUD endpoints.
 *
 * <p>Note: {@code name} is intentionally not annotated with bean-validation constraints
 * because {@code UserGroupController#createUserGroup} allows a blank name to fall back
 * to {@code description}. Emptiness of both fields together is rejected by
 * {@link de.frauas.design.backend.user.service.UserGroupService}.</p>
 *
 * @param userIds optional, only used in the PATCH /user_group/{id} request body: full replacement
 *                of the group members (the complete list of user IDs); omit or null to leave the
 *                members unchanged. Not included in response bodies.
 */
public record UserGroupDto(
    Integer id,
    @Size(max = 255) String name,
    @Size(max = 255) String description,
    @JsonInclude(JsonInclude.Include.NON_NULL) List<Integer> userIds
) {
    /** Maps a {@link UserGroup} entity to its API representation (member IDs omitted). */
    public static UserGroupDto from(UserGroup group) {
        // userIds intentionally omitted from response
        return new UserGroupDto(group.getId(), group.getName(), group.getDescription(), null);
    }
}
