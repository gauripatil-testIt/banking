package com.techverito.banking.service;

import com.techverito.banking.dto.CustomerRequest;
import com.techverito.banking.dto.CustomerResponse;
import com.techverito.banking.entity.Customer;
import com.techverito.banking.entity.CustomerStatus;
import com.techverito.banking.entity.IdType;
import com.techverito.banking.exception.DuplicateIdNumberException;
import com.techverito.banking.exception.ResourceNotFoundException;
import com.techverito.banking.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    private static final LocalDate DATE_OF_BIRTH = LocalDate.of(1990, 1, 1);

    @Mock
    CustomerRepository customerRepository;

    @InjectMocks
    CustomerService customerService;

    private CustomerRequest request() {
        return new CustomerRequest("John", "Doe", "john@example.com", "1234567890",
                "AB123456", IdType.PASSPORT, DATE_OF_BIRTH, CustomerStatus.ACTIVE);
    }

    private Customer customer(Long id) {
        return Customer.builder()
                .id(id).firstName("John").lastName("Doe")
                .email("john@example.com").phone("1234567890")
                .idNumber("AB123456").idType(IdType.PASSPORT).dateOfBirth(DATE_OF_BIRTH)
                .status(CustomerStatus.ACTIVE).build();
    }

    @Test
    void create_savesAndReturnsResponse() {
        Customer saved = customer(1L);
        when(customerRepository.findByIdNumber("AB123456")).thenReturn(Optional.empty());
        when(customerRepository.save(any())).thenReturn(saved);

        CustomerResponse res = customerService.create(request());

        assertThat(res.id()).isEqualTo(1L);
        assertThat(res.firstName()).isEqualTo("John");
        assertThat(res.status()).isEqualTo(CustomerStatus.ACTIVE);
        verify(customerRepository).save(any(Customer.class));
    }

    @Test
    void create_persistsIdentityFields() {
        when(customerRepository.findByIdNumber("AB123456")).thenReturn(Optional.empty());
        when(customerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerResponse res = customerService.create(request());

        assertThat(res.idNumber()).isEqualTo("AB123456");
        assertThat(res.idType()).isEqualTo(IdType.PASSPORT);
        assertThat(res.dateOfBirth()).isEqualTo(DATE_OF_BIRTH);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(captor.capture());
        assertThat(captor.getValue().getIdNumber()).isEqualTo("AB123456");
        assertThat(captor.getValue().getIdType()).isEqualTo(IdType.PASSPORT);
        assertThat(captor.getValue().getDateOfBirth()).isEqualTo(DATE_OF_BIRTH);
    }

    @Test
    void create_duplicateIdNumber_throwsExceptionAndDoesNotSave() {
        when(customerRepository.findByIdNumber("AB123456")).thenReturn(Optional.of(customer(2L)));

        assertThatThrownBy(() -> customerService.create(request()))
                .isInstanceOf(DuplicateIdNumberException.class)
                .hasMessage("ID number is already in use");

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void getById_found_returnsResponse() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer(1L)));

        CustomerResponse res = customerService.getById(1L);

        assertThat(res.email()).isEqualTo("john@example.com");
        assertThat(res.idNumber()).isEqualTo("AB123456");
        assertThat(res.idType()).isEqualTo(IdType.PASSPORT);
        assertThat(res.dateOfBirth()).isEqualTo(DATE_OF_BIRTH);
    }

    @Test
    void getById_notFound_throwsException() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getAll_returnsAll() {
        when(customerRepository.findAll()).thenReturn(List.of(customer(1L), customer(2L)));

        List<CustomerResponse> res = customerService.getAll();

        assertThat(res).hasSize(2);
        assertThat(res).allSatisfy(r -> {
            assertThat(r.idNumber()).isEqualTo("AB123456");
            assertThat(r.idType()).isEqualTo(IdType.PASSPORT);
            assertThat(r.dateOfBirth()).isEqualTo(DATE_OF_BIRTH);
        });
    }

    @Test
    void update_found_updatesFields() {
        Customer existing = customer(1L);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByIdNumberAndIdNot("AB123456", 1L)).thenReturn(false);
        when(customerRepository.save(any())).thenReturn(existing);

        CustomerResponse res = customerService.update(1L,
                new CustomerRequest("Jane", "Smith", "jane@example.com", "999",
                        "AB123456", IdType.DRIVERS_LICENSE, DATE_OF_BIRTH, CustomerStatus.INACTIVE));

        assertThat(res).isNotNull();
        verify(customerRepository).save(existing);
    }

    @Test
    void update_writesIdentityFieldsOntoEntity() {
        Customer existing = customer(1L);
        LocalDate newDob = LocalDate.of(1985, 5, 20);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByIdNumberAndIdNot("NEW-456", 1L)).thenReturn(false);
        when(customerRepository.save(any())).thenReturn(existing);

        CustomerResponse res = customerService.update(1L,
                new CustomerRequest("Jane", "Smith", "jane@example.com", "999",
                        "NEW-456", IdType.SSN, newDob, CustomerStatus.INACTIVE));

        assertThat(res.idNumber()).isEqualTo("NEW-456");
        assertThat(res.idType()).isEqualTo(IdType.SSN);
        assertThat(res.dateOfBirth()).isEqualTo(newDob);
        verify(customerRepository).save(existing);
    }

    @Test
    void update_ownIdNumber_isAllowed() {
        Customer existing = customer(1L);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByIdNumberAndIdNot("AB123456", 1L)).thenReturn(false);
        when(customerRepository.save(any())).thenReturn(existing);

        CustomerResponse res = customerService.update(1L, request());

        assertThat(res.idNumber()).isEqualTo("AB123456");
        verify(customerRepository).save(existing);
    }

    @Test
    void update_idNumberOwnedByAnotherCustomer_throwsExceptionAndDoesNotSave() {
        Customer existing = customer(1L);
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByIdNumberAndIdNot("OTHER-1", 1L)).thenReturn(true);

        CustomerRequest req = new CustomerRequest("Jane", "Smith", "jane@example.com", "999",
                "OTHER-1", IdType.NATIONAL_ID, DATE_OF_BIRTH, CustomerStatus.INACTIVE);

        assertThatThrownBy(() -> customerService.update(1L, req))
                .isInstanceOf(DuplicateIdNumberException.class)
                .hasMessage("ID number is already in use");

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void update_notFound_throwsException() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.update(99L, request()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_found_deletesById() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer(1L)));

        customerService.delete(1L);

        verify(customerRepository).deleteById(1L);
    }

    @Test
    void delete_notFound_throwsException() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
