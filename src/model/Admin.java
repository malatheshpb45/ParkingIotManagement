package model;

import enums.UserRole;
import java.util.Set;

/**
 * Administrator user with full control over floors, slots, maintenance, and pricing.
 * // OOP: Inheritance (extends User) + Polymorphism
 */
public class Admin extends User {

    public Admin(String username, String password, String fullName) {
        super(username, password, fullName, UserRole.ADMIN);
    }

    @Override
    public Set<String> getPermissions() {
        return getRole().getPermissions();
    }

    @Override
    public String getAccessScopeDescription() {
        return "Full system access: floors, slots, maintenance, pricing, parking, and reports.";
    }
}
