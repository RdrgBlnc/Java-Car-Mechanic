package com.carworkshop.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/** A workshop customer. One customer can own several vehicles. */
@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. CUS-0001. */
    @Column(unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 60)
    private String firstName;

    @Column(nullable = false, length = 60)
    private String lastName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 120)
    private String email;

    @Column(length = 200)
    private String address;

    @Column(length = 500)
    private String notes;

    @Column(nullable = false)
    private LocalDate registrationDate;

    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Vehicle> vehicles = new ArrayList<>();

    /** Required by JPA only. */
    protected Customer() {
    }

    public Customer(String firstName, String lastName, String phone, String email,
                    String address, LocalDate registrationDate) {
        applyContactDetails(firstName, lastName, phone, email, address);
        this.registrationDate = requireNonNull(registrationDate, "Registration date");
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Customer already has code " + this.code);
        }
        this.code = requireText(code, "Customer code");
    }

    public void updateContactDetails(String firstName, String lastName, String phone,
                                     String email, String address) {
        applyContactDetails(firstName, lastName, phone, email, address);
    }

    public void changeNotes(String notes) {
        this.notes = optionalText(notes);
    }

    /** Called only by the Vehicle constructor, to keep both sides of the relation in sync. */
    void registerVehicle(Vehicle vehicle) {
        vehicles.add(vehicle);
    }

    private void applyContactDetails(String firstName, String lastName, String phone,
                                     String email, String address) {
        this.firstName = requireText(firstName, "First name");
        this.lastName = requireText(lastName, "Last name");
        this.phone = requireText(phone, "Phone");
        String cleanEmail = optionalText(email);
        this.email = cleanEmail == null ? null : cleanEmail.toLowerCase(Locale.ROOT);
        this.address = optionalText(address);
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

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getAddress() {
        return address;
    }

    public String getNotes() {
        return notes;
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    /** Read-only view: add vehicles with new Vehicle(customer, ...). */
    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }
}
