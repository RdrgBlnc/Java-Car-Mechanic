package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requirePositiveAmount;
import static com.carworkshop.model.DomainValidation.requireText;

/** A mechanic with one specialty. Can be linked to the AppUser they log in with. */
@Entity
@Table(name = "mechanics")
public class Mechanic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. MEC-001. */
    @Column(unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 60)
    private String firstName;

    @Column(nullable = false, length = 60)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Specialty specialty;

    /** Labour rate per hour in EUR. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    @Column(nullable = false)
    private boolean active = true;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private AppUser user;

    /** Required by JPA only. */
    protected Mechanic() {
    }

    public Mechanic(String firstName, String lastName, Specialty specialty, BigDecimal hourlyRate) {
        this.firstName = requireText(firstName, "First name");
        this.lastName = requireText(lastName, "Last name");
        this.specialty = requireNonNull(specialty, "Specialty");
        this.hourlyRate = requirePositiveAmount(hourlyRate, "Hourly rate");
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Mechanic already has code " + this.code);
        }
        this.code = requireText(code, "Mechanic code");
    }

    public void changeHourlyRate(BigDecimal newRate) {
        this.hourlyRate = requirePositiveAmount(newRate, "Hourly rate");
    }

    public void linkUser(AppUser appUser) {
        requireNonNull(appUser, "User");
        if (!appUser.hasRole(UserRole.MECHANIC)) {
            throw new InvalidRequestException("Only users with role MECHANIC can be linked to a mechanic");
        }
        this.user = appUser;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public boolean hasSpecialty(Specialty expected) {
        return specialty == expected;
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Specialty getSpecialty() {
        return specialty;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public boolean isActive() {
        return active;
    }

    public AppUser getUser() {
        return user;
    }
}
