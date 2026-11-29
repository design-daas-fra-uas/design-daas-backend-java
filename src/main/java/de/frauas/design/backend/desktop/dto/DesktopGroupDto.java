package de.frauas.design.backend.desktop.dto;

import de.frauas.design.backend.desktop.model.Desktop;
import de.frauas.design.backend.desktop.model.DesktopGroup;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Response payload for {@code DesktopGroup} read endpoints. */
public record DesktopGroupDto(
    Integer id,
    @Size(max = 255) String description,
    List<Integer> desktopIds
) {
    /** Maps a {@link DesktopGroup} entity to its API representation. */
    public static DesktopGroupDto from(DesktopGroup g) {
        return new DesktopGroupDto(g.getId(), g.getDescription(), g.getDesktops().stream().map(Desktop::getId).toList());
    }
}
