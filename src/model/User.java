package model;

import enums.UserRole;
import java.util.Set;

/**
 * Abstract base class for system users with role-based permissions.
 * // OOP: Abstraction + Encapsulation
 */
public abstract class User {

    private String username;
    private String password;
    private String fullName;
    private final UserRole role;

    protected User(String username, String password, String fullName, UserRole role) {
        setUsername(username);
        setPassword(password);
        setFullName(fullName);
        if (role == null) {
            throw new IllegalArgumentException("User role cannot be null.");
        }
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public final void setUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        this.username = username.trim().toLowerCase();
    }

    public String getPassword() {
        return password;
    }

    public final void setPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        this.password = password;
    }

    public String getFullName() {
        return fullName;
    }

    public final void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }

    public UserRole getRole() {
        return role;
    }

    public boolean verifyPassword(String candidate) {
        return password.equals(candidate);
    }

    public boolean canPerform(String permission) {
        return getPermissions().contains(permission);
    }

    // OOP: Abstract methods implemented by Admin and Attendant subclasses
    public abstract Set<String> getPermissions();

    public abstract String getAccessScopeDescription();
}
