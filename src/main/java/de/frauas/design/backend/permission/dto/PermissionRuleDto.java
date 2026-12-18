package de.frauas.design.backend.permission.dto;

/**
 * Response payload for one permission rule.
 *
 * <p>{@code subjectId} is a user id or a user-group id and {@code targetId} an endpoint id
 * or an endpoint-group id, depending on {@code kind}. {@code id} is only unique within one
 * kind, which is why deleting a rule needs both. {@code targetName} is the function or
 * endpoint-group name, so clients do not need a second lookup.</p>
 */
public record PermissionRuleDto(
    Integer id,
    PermissionRuleKind kind,
    Integer subjectId,
    Integer targetId,
    String targetName,
    boolean allow
) {
}
