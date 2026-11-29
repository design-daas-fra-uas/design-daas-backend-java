package de.frauas.design.backend.desktop.dto;

import de.frauas.design.backend.desktop.model.Desktop;
import de.frauas.design.backend.desktop.model.DesktopGroup;

import java.util.List;

/**
 * Response payload for {@code Desktop} read endpoints.
 */
public record DesktopDto(Integer id, String description, List<Integer> groups) {
    /**
     * IDs of DesktopGroups this desktop belongs to.
     */

    /**
     * Maps a {@link Desktop} entity to its API representation.
     */
    public static DesktopDto from(Desktop d) {
        return new DesktopDto(d.getId(), d.getDescription(), d.getDesktopGroups().stream().map(DesktopGroup::getId).toList());
    }
}
