package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Locale;

import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * A person who logs in to the system.
 * Called AppUser because "user" is a reserved word in SQL.
 * A password field can be added in step D7 (Spring Security).
 */
@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(nullable = false)
    private boolean active = true;

    /** Required by JPA only. */
    protected AppUser() {
    }

    public AppUser(String username, String fullName, UserRole role) {
        String cleanUsername = requireText(username, "Username").toLowerCase(Locale.ROOT);
        if (!cleanUsername.matches("[a-z0-9._-]{3,40}")) {
            throw new InvalidRequestException(
                    "Username must have 3-40 characters: letters, digits, '.', '_' or '-'");
        }
        this.username = cleanUsername;
        this.fullName = requireText(fullName, "Full name");
        this.role = requireNonNull(role, "Role");
    }

    public void changeRole(UserRole newRole) {
        this.role = requireNonNull(newRole, "Role");
    }

    public void changeFullName(String newFullName) {
        this.fullName = requireText(newFullName, "Full name");
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public boolean hasRole(UserRole expected) {
        return role == expected;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }
}
