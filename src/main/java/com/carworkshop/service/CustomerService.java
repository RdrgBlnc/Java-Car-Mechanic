package com.carworkshop.service;

import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.exception.CustomerNotFoundException;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * F1: register, search, view and update customers.
 * Reading requires a signed-in user; registering and updating: RECEPTIONIST or ADMIN.
 */
@Service
@Transactional
public class CustomerService {

    static final String ENTITY_TYPE = "Customer";

    private final CustomerRepository customerRepository;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public CustomerService(CustomerRepository customerRepository, AuditService auditService,
                           AccessPolicy accessPolicy, Clock clock) {
        this.customerRepository = customerRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    public Customer registerCustomer(CustomerRequest request, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        ensureEmailIsFree(request.email(), null);

        Customer customer = new Customer(request.firstName(), request.lastName(), request.phone(),
                request.email(), request.address(), LocalDate.now(clock));
        customer.changeNotes(request.notes());

        Customer saved = customerRepository.save(customer);
        saved.assignCode(BusinessCode.CUSTOMER.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), performedBy);
        return saved;
    }

    /** Other services use this to load a customer: it never returns null. */
    @Transactional(readOnly = true)
    public Customer getCustomer(String code) {
        accessPolicy.requireCurrentUser();
        return customerRepository.findByCode(code)
                .orElseThrow(() -> new CustomerNotFoundException(code));
    }

    /** Blank term = all customers, sorted by last name. */
    @Transactional(readOnly = true)
    public List<Customer> searchCustomers(String term) {
        accessPolicy.requireCurrentUser();
        if (term == null || term.isBlank()) {
            return customerRepository.findAllByOrderByLastNameAscFirstNameAsc();
        }
        return customerRepository.search(term.trim());
    }

    public Customer updateCustomer(String code, CustomerRequest request, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Customer customer = getCustomer(code);
        ensureEmailIsFree(request.email(), customer.getEmail());

        Map<String, String> before = snapshot(customer);
        customer.updateContactDetails(request.firstName(), request.lastName(), request.phone(),
                request.email(), request.address());
        customer.changeNotes(request.notes());
        Map<String, String> after = snapshot(customer);

        before.forEach((field, oldValue) -> {
            String newValue = after.get(field);
            if (!AuditService.sameValue(oldValue, newValue)) {
                auditService.recordFieldChange(ENTITY_TYPE, code, field, oldValue, newValue, performedBy);
            }
        });
        return customer;
    }

    private void ensureEmailIsFree(String newEmail, String currentEmail) {
        if (newEmail == null || newEmail.isBlank()) {
            return;
        }
        String normalized = newEmail.trim().toLowerCase(Locale.ROOT);
        if (normalized.equalsIgnoreCase(currentEmail)) {
            return;
        }
        if (customerRepository.existsByEmailIgnoreCase(normalized)) {
            throw new DuplicateResourceException(ENTITY_TYPE, "email", normalized);
        }
    }

    /** LinkedHashMap because values can be null (Map.of does not allow null). */
    private static Map<String, String> snapshot(Customer customer) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("firstName", customer.getFirstName());
        values.put("lastName", customer.getLastName());
        values.put("phone", customer.getPhone());
        values.put("email", customer.getEmail());
        values.put("address", customer.getAddress());
        values.put("notes", customer.getNotes());
        return values;
    }
}
