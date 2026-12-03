package org.vros.customer.internal.port;

import org.vros.customer.api.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository {

    Customer save(Customer customer);
    List<Customer> findAll();
    Optional<Customer> findById(Long id);
    Optional<Customer> findByEmail(String email);
    List<Customer> findByNameContainingIgnoreCase(String keyword);
    int updateAddress(Long id, String address);
    void deleteById(Long id);
}
