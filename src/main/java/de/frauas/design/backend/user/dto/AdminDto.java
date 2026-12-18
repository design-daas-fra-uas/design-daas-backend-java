package de.frauas.design.backend.user.dto;

import de.frauas.design.backend.user.model.Admin;

/** Response payload for admin endpoints. Admins have no groups and are always enabled on creation. */
public record AdminDto(Integer id, String name, String email, String role) {
    /** Maps an {@link Admin} entity to its API representation. */
    public static AdminDto from(Admin admin) {
        return new AdminDto(admin.getId(), admin.getName(), admin.getEmail(), admin.getRole());
    }
}
