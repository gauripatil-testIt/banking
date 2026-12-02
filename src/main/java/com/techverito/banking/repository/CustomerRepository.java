package com.techverito.banking.repository;

import com.techverito.banking.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdNumber(String idNumber);

    boolean existsByIdNumberAndIdNot(String idNumber, Long id);
}
