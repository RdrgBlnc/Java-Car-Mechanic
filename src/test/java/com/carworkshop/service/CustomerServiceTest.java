package com.carworkshop.service;

import static org.mockito.Mockito.verifyNoInteractions;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.exception.CustomerNotFoundException;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.model.Customer;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    CustomerRepository customerRepository;

    @Mock
    AuditService auditService;

    @Mock
    AccessPolicy accessPolicy;

    CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, auditService, accessPolicy, TestData.fixedClock());
    }

    @Test
    void registerCustomer_assignsCodeFromIdAndRecordsAudit() {
        // Arrange
        when(customerRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(TestData.saveWithId(7L));

        // Act
        Customer result = customerService.registerCustomer(TestData.customerRequest(), "reception1");

        // Assert
        assertEquals("CUS-0007", result.getCode());
        assertEquals(TestData.NOW.toLocalDate(), result.getRegistrationDate());
        verify(auditService).recordCreation("Customer", "CUS-0007", "reception1");
    }

    @Test
    void registerCustomer_rejectsEmailAlreadyUsedIgnoringCase() {
        // Arrange
        CustomerRequest request = new CustomerRequest("Johnny", "Smith", "+34 611 111 111",
                "John@Example.com", null, null);
        when(customerRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(true);

        // Act + Assert
        assertThrows(DuplicateResourceException.class,
                () -> customerService.registerCustomer(request, "reception1"));
        verify(customerRepository, never()).save(any());
    }

    @Test
    void getCustomer_throwsNotFoundForUnknownCode() {
        when(customerRepository.findByCode("CUS-9999")).thenReturn(Optional.empty());

        CustomerNotFoundException ex = assertThrows(CustomerNotFoundException.class,
                () -> customerService.getCustomer("CUS-9999"));

        assertTrue(ex.getMessage().contains("CUS-9999"));
    }

    @Test
    void customerReads_requireASignedInUserBeforeQueryingTheDatabase() {
        when(accessPolicy.requireCurrentUser())
                .thenThrow(new UnauthorizedActionException("This action requires a user"));

        assertThrows(UnauthorizedActionException.class, () -> customerService.searchCustomers(null));
        assertThrows(UnauthorizedActionException.class, () -> customerService.getCustomer("CUS-0001"));
        verifyNoInteractions(customerRepository);
    }

    @Test
    void searchCustomers_withBlankTerm_returnsAllCustomers() {
        when(customerRepository.findAllByOrderByLastNameAscFirstNameAsc()).thenReturn(List.of(TestData.customer()));

        List<Customer> result = customerService.searchCustomers("   ");

        assertEquals(1, result.size());
        verify(customerRepository, never()).search(anyString());
    }

    @Test
    void updateCustomer_auditsOnlyTheFieldsThatChanged() {
        // Arrange: same data as TestData.customer(), only the phone is new
        Customer customer = TestData.customer();
        when(customerRepository.findByCode("CUS-0001")).thenReturn(Optional.of(customer));
        CustomerRequest request = new CustomerRequest("John", "Smith", "+34 611 111 111",
                "john@example.com", "Madrid, Spain", null);

        // Act
        Customer result = customerService.updateCustomer("CUS-0001", request, "reception1");

        // Assert
        assertEquals("+34 611 111 111", result.getPhone());
        verify(auditService).recordFieldChange("Customer", "CUS-0001", "phone",
                "+34 600 000 000", "+34 611 111 111", "reception1");
        verifyNoMoreInteractions(auditService);
    }

    @Test
    void registerCustomer_isForbiddenForUsersWithoutFrontDeskRole() {
        // Arrange: the current user is, for example, a mechanic
        when(accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN))
                .thenThrow(new UnauthorizedActionException("User 'engine1' (MECHANIC) is not allowed to do this"));

        // Act + Assert
        assertThrows(UnauthorizedActionException.class,
                () -> customerService.registerCustomer(TestData.customerRequest(), "engine1"));
        verifyNoInteractions(customerRepository, auditService);
    }
}
