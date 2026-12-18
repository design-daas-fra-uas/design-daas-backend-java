package de.frauas.design.backend.permission.dto;

import java.util.Map;

/**
 * Response payload for permission checks (see {@code PermissionController} and
 * {@code PermissionService}).
 *
 * <p>Mirrors the JSON shape expected by design-daas:
 * <pre>{@code
 * {
 *   "result": "allow" | "deny",
 *   "user": { "id": 1, "name": "john" }
 * }
 * }</pre>
 *
 * @param result either {@code "allow"} or {@code "deny"}
 * @param user   basic info about the user the check was performed for: {@code {id, name}}
 */
public record PermissionResultDto(String result, Map<String, Object> user) {
    private static final String RESULT_ALLOW = "allow";
    private static final String RESULT_DENY = "deny";

    /**
     * Builds an "allow" result for the given user.
     *
     * @param userId   the user's ID
     * @param userName the user's display name
     */
    public static PermissionResultDto allow(Integer userId, String userName) {
        return of(RESULT_ALLOW, userId, userName);
    }

    /**
     * Builds a "deny" result for the given user.
     *
     * @param userId   the user's ID
     * @param userName the user's display name
     */
    public static PermissionResultDto deny(Integer userId, String userName) {
        return of(RESULT_DENY, userId, userName);
    }

    private static PermissionResultDto of(String result, Integer userId, String userName) {
        return new PermissionResultDto(result, Map.of("id", userId, "name", userName));
    }
}
