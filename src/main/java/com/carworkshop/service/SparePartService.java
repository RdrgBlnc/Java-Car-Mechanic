package com.carworkshop.service;

import com.carworkshop.dto.request.SparePartRequest;
import com.carworkshop.dto.request.SparePartUpdateRequest;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.SparePartNotFoundException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.SparePartRepository;
import com.carworkshop.security.AccessPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F5 spare-parts catalogue and stock.
 * Reading is open to everybody; changing the catalogue or the stock: PARTS_MANAGER or ADMIN.
 * Reserving and using parts for repair jobs is done by {@link PartUsageService}.
 *
 * Every operation runs in a transaction, and SparePart has a {@code @Version}: if two users change
 * the same part at the same moment, the second one gets a 409 and the stock never goes negative.
 */
@Service
@Transactional
public class SparePartService {

    private static final Logger log = LoggerFactory.getLogger(SparePartService.class);
    static final String ENTITY_TYPE = "SparePart";

    private final SparePartRepository sparePartRepository;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public SparePartService(SparePartRepository sparePartRepository, AuditService auditService,
                            AccessPolicy accessPolicy) {
        this.sparePartRepository = sparePartRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    public SparePart createPart(SparePartRequest request) {
        AppUser user = requireStockManager();
        String partNumber = SparePart.normalizePartNumber(request.partNumber());
        if (sparePartRepository.existsByPartNumber(partNumber)) {
            throw new DuplicateResourceException("Spare part", "part number", partNumber);
        }
        SparePart part = new SparePart(partNumber, request.name(), request.unitPrice(),
                request.initialStock(), request.reorderLevel());
        SparePart saved = sparePartRepository.save(part);
        saved.assignCode(BusinessCode.SPARE_PART.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), user.getUsername());
        warnIfLow(saved);
        return saved;
    }

    /** Other services use this to load a part: it never returns null. */
    @Transactional(readOnly = true)
    public SparePart getPart(String code) {
        return sparePartRepository.findByCode(code)
                .orElseThrow(() -> new SparePartNotFoundException(code));
    }

    /** A part that can still be put on a repair job. */
    @Transactional(readOnly = true)
    public SparePart getActivePart(String code) {
        SparePart part = getPart(code);
        if (!part.isActive()) {
            throw new InvalidRequestException("Spare part " + code + " is no longer in the catalogue");
        }
        return part;
    }

    /** Active parts; optionally only those whose name contains {@code search}, or only the low-stock ones. */
    @Transactional(readOnly = true)
    public List<SparePart> listParts(String search, boolean lowStockOnly) {
        if (lowStockOnly) {
            return sparePartRepository.findLowStock();
        }
        if (search != null && !search.isBlank()) {
            return sparePartRepository.findByActiveTrueAndNameContainingIgnoreCaseOrderByNameAsc(search.trim());
        }
        return sparePartRepository.findByActiveTrueOrderByNameAsc();
    }

    /** Goods received from a supplier. */
    public SparePart addStock(String code, int quantity) {
        AppUser user = requireStockManager();
        SparePart part = getPart(code);
        int before = part.getStockQuantity();
        part.addStock(quantity);
        auditService.recordFieldChange(ENTITY_TYPE, code, "stockQuantity", before, part.getStockQuantity(),
                user.getUsername());
        return part;
    }

    /** Name, price and reorder level. A price change does not affect quotes or invoices already made. */
    public SparePart updatePart(String code, SparePartUpdateRequest request) {
        AppUser user = requireStockManager();
        SparePart part = getPart(code);
        Map<String, Object> before = snapshot(part);
        part.rename(request.name());
        part.changeUnitPrice(request.unitPrice());
        part.changeReorderLevel(request.reorderLevel());
        Map<String, Object> after = snapshot(part);
        before.forEach((field, oldValue) -> {
            Object newValue = after.get(field);
            if (!AuditService.sameValue(oldValue, newValue)) {
                auditService.recordFieldChange(ENTITY_TYPE, code, field, oldValue, newValue, user.getUsername());
            }
        });
        warnIfLow(part);
        return part;
    }

    /** Removes the part from the catalogue; parts already on jobs keep their history. */
    public SparePart deactivate(String code) {
        AppUser user = requireStockManager();
        SparePart part = getPart(code);
        if (part.isActive()) {
            part.deactivate();
            auditService.recordFieldChange(ENTITY_TYPE, code, "active", true, false, user.getUsername());
        }
        return part;
    }

    /** Logged as a warning; the API also shows lowStock = true and GET /api/parts?lowStock=true lists them. */
    void warnIfLow(SparePart part) {
        if (part.isActive() && part.isLowStock()) {
            log.warn("Low stock: {} ({}) has {} available, reorder level {}", part.getCode(), part.getName(),
                    part.getAvailableQuantity(), part.getReorderLevel());
        }
    }

    private AppUser requireStockManager() {
        return accessPolicy.requireAnyRole(UserRole.PARTS_MANAGER, UserRole.ADMIN);
    }

    private static Map<String, Object> snapshot(SparePart part) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", part.getName());
        values.put("unitPrice", part.getUnitPrice());
        values.put("reorderLevel", part.getReorderLevel());
        return values;
    }
}
