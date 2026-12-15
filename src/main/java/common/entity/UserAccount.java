package common.entity;

import java.util.*;

public class UserAccount {
    private int id;
    private String username;
    private String passwordHash;
    private UserRole role;

    public UserAccount(int id, String username, String passwordHash, UserRole role) {
        this.id = id;
        this.username = Objects.requireNonNull(username, "username");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.role = Objects.requireNonNull(role, "role");
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String value) {
        this.username = Objects.requireNonNull(value, "username");
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String value) {
        this.passwordHash = Objects.requireNonNull(value, "passwordHash");
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole value) {
        this.role = Objects.requireNonNull(value, "role");
    }
}
