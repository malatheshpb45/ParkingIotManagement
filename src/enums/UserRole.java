package enums;

import java.util.Collections;
import java.util.Set;

/**
 * Enum representing user roles and their associated permissions.
 * // OOP: Enum with immutable permission sets and authorization helper
 */
public enum UserRole {
    ATTENDANT("Attendant", Set.of(
        "VIEW_DASHBOARD",
        "PARK_VEHICLE",
        "UNPARK_VEHICLE",
        "SEARCH_VEHICLE",
        "VIEW_HISTORY",
        "RESERVE_SLOT"
    )),
    ADMIN("Administrator", Set.of(
        "VIEW_DASHBOARD",
        "PARK_VEHICLE",
        "UNPARK_VEHICLE",
        "SEARCH_VEHICLE",
        "VIEW_HISTORY",
        "RESERVE_SLOT",
        "MANAGE_FLOORS",
        "MANAGE_SLOTS",
        "MANAGE_MAINTENANCE",
        "MANAGE_PRICING"
    ));

    private final String displayName;
    private final Set<String> permissions;

    UserRole(String displayName, Set<String> permissions) {
        this.displayName = displayName;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }
}
