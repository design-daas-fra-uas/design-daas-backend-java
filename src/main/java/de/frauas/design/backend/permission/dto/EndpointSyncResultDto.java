package de.frauas.design.backend.permission.dto;

/** Response payload for PUT /endpoints/sync: how many endpoints the sync changed. */
public record EndpointSyncResultDto(int added, int updated, int deleted) {
    /** Names that were not known before. */
    /** Known names whose description changed. */
    /** Known names that are no longer in the list (deleted with their rules). */
}
