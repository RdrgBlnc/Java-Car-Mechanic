package com.carworkshop.model;

import com.carworkshop.exception.InsufficientStockException;
import com.carworkshop.exception.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.util.Locale;

import static com.carworkshop.model.DomainValidation.requireBetween;
import static com.carworkshop.model.DomainValidation.requirePositiveAmount;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * A spare part kept in stock (F5), e.g. PRT-0001 "Brake pads (front)".
 *
 * <ul>
 *   <li>stockQuantity: units physically on the shelf.</li>
 *   <li>reservedQuantity: units held for approved repair orders, not used yet.</li>
 *   <li>available = stock - reserved: what can still be promised to someone else.</li>
 * </ul>
 * Stock can never go negative: every operation checks it and throws {@link InsufficientStockException} (422).
 * {@code @Version} protects against two users changing the same part at the same moment (409).
 */
@Entity
@Table(name = "spare_parts")
public class SparePart {

    public static final int MAX_QUANTITY = 100_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. PRT-0001. */
    @Column(unique = true, length = 20)
    private String code;

    /** Manufacturer reference, stored in upper case, e.g. "BOSCH-0986494". */
    @Column(nullable = false, unique = true, length = 40)
    private String partNumber;

    @Column(nullable = false, length = 100)
    private String name;

    /** Price charged to the customer per unit, in EUR. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int stockQuantity;

    @Column(nullable = false)
    private int reservedQuantity;

    /** A warning is shown when the available quantity falls to this level or below. */
    @Column(nullable = false)
    private int reorderLevel;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    private long version;

    /** Required by JPA only. */
    protected SparePart() {
    }

    public SparePart(String partNumber, String name, BigDecimal unitPrice, int initialStock, int reorderLevel) {
        this.partNumber = normalizePartNumber(partNumber);
        this.name = requireText(name, "Part name");
        this.unitPrice = requirePositiveAmount(unitPrice, "Unit price");
        this.stockQuantity = requireBetween(initialStock, 0, MAX_QUANTITY, "Initial stock");
        this.reorderLevel = requireBetween(reorderLevel, 0, MAX_QUANTITY, "Reorder level");
    }

    public static String normalizePartNumber(String partNumber) {
        return requireText(partNumber, "Part number").toUpperCase(Locale.ROOT);
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Spare part already has code " + this.code);
        }
        this.code = requireText(code, "Spare part code");
    }

    // ---------- Stock operations ----------

    /** Goods received from a supplier. */
    public void addStock(int quantity) {
        int units = requirePositiveQuantity(quantity);
        if (stockQuantity + units > MAX_QUANTITY) {
            throw new InvalidRequestException("Stock of " + code + " cannot exceed " + MAX_QUANTITY + " units");
        }
        stockQuantity += units;
    }

    /** Holds units for an approved order. They stay on the shelf but are no longer available. */
    public void reserve(int quantity) {
        int units = requirePositiveQuantity(quantity);
        if (units > getAvailableQuantity()) {
            throw new InsufficientStockException(code, units, getAvailableQuantity());
        }
        reservedQuantity += units;
    }

    /** Gives reserved units back (order cancelled, part not needed). */
    public void releaseReservation(int quantity) {
        int units = requirePositiveQuantity(quantity);
        if (units > reservedQuantity) {
            throw new InvalidRequestException("Only " + reservedQuantity + " unit(s) of " + code
                    + " are reserved, cannot release " + units);
        }
        reservedQuantity -= units;
    }

    /** Uses units that were reserved for the order: they leave the shelf. */
    public void consumeReserved(int quantity) {
        int units = requirePositiveQuantity(quantity);
        if (units > reservedQuantity) {
            throw new InvalidRequestException("Only " + reservedQuantity + " unit(s) of " + code
                    + " are reserved, cannot use " + units);
        }
        reservedQuantity -= units;
        stockQuantity -= units;
    }

    /** Uses units that were not reserved (an unplanned part): only the available ones can be taken. */
    public void consumeAvailable(int quantity) {
        int units = requirePositiveQuantity(quantity);
        if (units > getAvailableQuantity()) {
            throw new InsufficientStockException(code, units, getAvailableQuantity());
        }
        stockQuantity -= units;
    }

    public void changeUnitPrice(BigDecimal newPrice) {
        this.unitPrice = requirePositiveAmount(newPrice, "Unit price");
    }

    public void changeReorderLevel(int newLevel) {
        this.reorderLevel = requireBetween(newLevel, 0, MAX_QUANTITY, "Reorder level");
    }

    public void rename(String newName) {
        this.name = requireText(newName, "Part name");
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public int getAvailableQuantity() {
        return stockQuantity - reservedQuantity;
    }

    /** True when the available quantity is at or below the reorder level. */
    public boolean isLowStock() {
        return getAvailableQuantity() <= reorderLevel;
    }

    private static int requirePositiveQuantity(int quantity) {
        return requireBetween(quantity, 1, MAX_QUANTITY, "Quantity");
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getPartNumber() {
        return partNumber;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public boolean isActive() {
        return active;
    }
}
