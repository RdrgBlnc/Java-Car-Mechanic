package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Locale;
import java.util.Objects;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireBetween;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/** A customer's vehicle. The licence plate is unique and cannot change. */
@Entity
@Table(name = "vehicles")
public class Vehicle {

    public static final int MIN_YEAR = 1900;
    public static final int MAX_YEAR = 2100;
    private static final int VIN_LENGTH = 17;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. VEH-0001. */
    @Column(unique = true, length = 20)
    private String code;

    /** Stored normalised: upper case, no spaces or dashes ("1234-abc" -> "1234ABC"). */
    @Column(nullable = false, unique = true, length = 15)
    private String licensePlate;

    @Column(nullable = false, length = 40)
    private String brand;

    @Column(nullable = false, length = 40)
    private String model;

    @Column(name = "manufacture_year", nullable = false)
    private int manufactureYear;

    @Column(length = VIN_LENGTH)
    private String vin;

    @Column(nullable = false)
    private int mileageKm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    /** Required by JPA only. */
    protected Vehicle() {
    }

    public Vehicle(Customer owner, String licensePlate, String brand, String model,
                   int manufactureYear, int mileageKm, String vin) {
        this.customer = requireNonNull(owner, "Vehicle owner");
        this.licensePlate = normalizePlate(licensePlate);
        applyDetails(brand, model, manufactureYear, vin);
        this.mileageKm = requireBetween(mileageKm, 0, Integer.MAX_VALUE, "Mileage (km)");
        owner.registerVehicle(this);
    }

    /** "1234-abc" or "1234 ABC" -> "1234ABC". Use it before searching by plate too. */
    public static String normalizePlate(String plate) {
        String cleaned = requireText(plate, "Licence plate")
                .replaceAll("[\\s-]", "")
                .toUpperCase(Locale.ROOT);
        if (!cleaned.matches("[A-Z0-9]{4,10}")) {
            throw new InvalidRequestException("Licence plate '" + plate + "' is not valid");
        }
        return cleaned;
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Vehicle already has code " + this.code);
        }
        this.code = requireText(code, "Vehicle code");
    }

    public void updateDetails(String brand, String model, int manufactureYear, String vin) {
        applyDetails(brand, model, manufactureYear, vin);
    }

    /** Mileage can only go up: a lower value is almost certainly a typing mistake. */
    public void updateMileage(int newMileageKm) {
        if (newMileageKm < mileageKm) {
            throw new InvalidRequestException("Mileage cannot go down (current: " + mileageKm
                    + " km, new: " + newMileageKm + " km)");
        }
        this.mileageKm = newMileageKm;
    }

    /** Works with Hibernate proxies too, because it compares IDs when both are saved. */
    public boolean isOwnedBy(Customer candidate) {
        if (candidate == null) {
            return false;
        }
        if (customer == candidate) {
            return true;
        }
        return customer.getId() != null && Objects.equals(customer.getId(), candidate.getId());
    }

    private void applyDetails(String brand, String model, int manufactureYear, String vin) {
        this.brand = requireText(brand, "Brand");
        this.model = requireText(model, "Model");
        this.manufactureYear = requireBetween(manufactureYear, MIN_YEAR, MAX_YEAR, "Manufacture year");
        String cleanVin = optionalText(vin);
        if (cleanVin != null && cleanVin.length() != VIN_LENGTH) {
            throw new InvalidRequestException("VIN must have exactly " + VIN_LENGTH + " characters");
        }
        this.vin = cleanVin == null ? null : cleanVin.toUpperCase(Locale.ROOT);
    }

    public String getDescription() {
        return brand + " " + model + " (" + licensePlate + ")";
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public int getManufactureYear() {
        return manufactureYear;
    }

    public String getVin() {
        return vin;
    }

    public int getMileageKm() {
        return mileageKm;
    }

    public Customer getCustomer() {
        return customer;
    }
}
