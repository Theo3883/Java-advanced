package org.vros.customer.api;

import org.vros.customer.api.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerService {
    Customer save(Customer customer);
    List<Customer> findAll();
    Optional<Customer> findById(Long id);
    Optional<Customer> findByEmail(String email);
    List<Customer> searchByName(String keyword);
    int updateAddress(Long id, String address);
    void deleteById(Long id);
}
