package model;

import enums.UserRole;
import java.util.Set;

/**
 * Parking attendant user who handles daily vehicle entry/exit, search, and reservations.
 * // OOP: Inheritance (extends User) + Polymorphism
 */
public class Attendant extends User {

    public Attendant(String username, String password, String fullName) {
        super(username, password, fullName, UserRole.ATTENDANT);
    }

    @Override
    public Set<String> getPermissions() {
        return getRole().getPermissions();
    }

    @Override
    public String getAccessScopeDescription() {
        return "Operational access: dashboard, park/unpark vehicles, search, and slot reservation.";
    }
}
