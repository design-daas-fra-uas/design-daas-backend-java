package de.frauas.design.backend.user.dto;

import de.frauas.design.backend.user.model.User;
import de.frauas.design.backend.user.model.UserGroup;

import java.util.List;

/** Response payload for regular-user endpoints; {@code groups} holds the user's group IDs. */
public record UserDto(
    Integer id,
    String name,
    String email,
    String role,
    List<Integer> groups,
    boolean enabled
) {
    /** Maps a {@link User} entity to its API representation, exposing its group IDs. */
    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.getGroups().stream().map(UserGroup::getId).toList(), user.isEnabled());
    }
}
