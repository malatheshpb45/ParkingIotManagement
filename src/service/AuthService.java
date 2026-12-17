package service;

import enums.UserRole;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import model.Admin;
import model.Attendant;
import model.User;
import repository.CsvFileRepository;

/**
 * Handles user authentication, session tokens, and role-based permission checks.
 * // OOP: Runtime Polymorphism via User parent references (Admin / Attendant)
 */
public class AuthService {

    private final Map<String, User> users = new ConcurrentHashMap<>();
    private final Map<String, User> activeSessions = new ConcurrentHashMap<>();
    private final CsvFileRepository<User, String> userRepository;

    public AuthService(Path dataDir) {
        this.userRepository = new CsvFileRepository<>(
            dataDir.resolve("users.csv"),
            "username,password,fullName,role",
            user -> String.join(",",
                CsvFileRepository.escapeCsv(user.getUsername()),
                CsvFileRepository.escapeCsv(user.getPassword()),
                CsvFileRepository.escapeCsv(user.getFullName()),
                user.getRole().name()
            ),
            line -> {
                List<String> parts = CsvFileRepository.parseCsvLine(line);
                String username = parts.get(0);
                String password = parts.get(1);
                String fullName = parts.get(2);
                UserRole role = UserRole.valueOf(parts.get(3).trim());
                return role == UserRole.ADMIN
                    ? new Admin(username, password, fullName)
                    : new Attendant(username, password, fullName);
            },
            User::getUsername
        );
        loadOrSeedUsers();
    }

    private void loadOrSeedUsers() {
        try {
            if (userRepository.exists()) {
                for (User user : userRepository.loadAll()) {
                    users.put(user.getUsername(), user);
                }
            }
        } catch (IOException ex) {
            System.err.println("Warning: Could not load users.csv: " + ex.getMessage());
        }

        if (users.isEmpty()) {
            // Seed default Admin and Attendant accounts
            User admin = new Admin("admin", "admin123", "Alex Morgan (Admin)");
            User attendant = new Attendant("attendant", "att123", "Sam Patel (Attendant)");
            users.put(admin.getUsername(), admin);
            users.put(attendant.getUsername(), attendant);
            try {
                userRepository.saveAll(new ArrayList<>(users.values()));
            } catch (IOException ex) {
                System.err.println("Warning: Could not persist default users: " + ex.getMessage());
            }
        }
    }

    public Optional<LoginSession> login(String username, String password) {
        if (username == null || password == null) {
            return Optional.empty();
        }
        User user = users.get(username.trim().toLowerCase());
        if (user == null || !user.verifyPassword(password)) {
            return Optional.empty();
        }
        String token = UUID.randomUUID().toString();
        activeSessions.put(token, user);
        return Optional.of(new LoginSession(token, user));
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            activeSessions.remove(token);
        }
    }

    public Optional<User> authenticate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(activeSessions.get(token.trim()));
    }

    public User requirePermission(String token, String permission) {
        User user = authenticate(token)
            .orElseThrow(() -> new SecurityException("UNAUTHORIZED: Please log in to continue."));
        if (permission != null && !user.canPerform(permission)) {
            throw new SecurityException("FORBIDDEN: Role " + user.getRole().getDisplayName()
                + " does not have permission '" + permission + "'.");
        }
        return user;
    }

    public static class LoginSession {
        private final String token;
        private final User user;

        public LoginSession(String token, User user) {
            this.token = token;
            this.user = user;
        }

        public String getToken() {
            return token;
        }

        public User getUser() {
            return user;
        }
    }
}
