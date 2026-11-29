package de.frauas.design.backend.permission.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for POST /permission_rule. {@code subjectId} and {@code targetId} are
 * interpreted according to {@code kind} (see {@link PermissionRuleKind}).
 */
public record PermissionRuleCreateRequest(
    @NotNull PermissionRuleKind kind,
    @NotNull Integer subjectId,
    @NotNull Integer targetId,
    @NotNull Boolean allow
) {
}
