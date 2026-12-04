package org.vros.customer.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.customer.domain.CustomerEntity;
import org.vros.customer.domain.CustomerRepository;
import org.vros.platform.exception.ConflictException;
import org.vros.platform.exception.ResourceNotFoundException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository repository;

    public List<CustomerEntity> findAll() {
        return repository.findAll();
    }

    public Optional<CustomerEntity> findById(Long id) {
        return repository.findById(id);
    }

    public Optional<CustomerEntity> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    public List<CustomerEntity> search(String keyword) {
        return repository.findByNameContainingIgnoreCase(keyword);
    }

    @Transactional
    public CustomerEntity create(CustomerRequest request) {
        if (repository.findByEmail(request.getEmail()).isPresent()) {
            throw ConflictException.emailInUse(request.getEmail());
        }
        return repository.save(CustomerEntity.builder()
                .name(request.getName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .lat(request.getLat())
                .lng(request.getLng())
                .build());
    }

    @Transactional
    public CustomerEntity update(Long id, CustomerRequest request) {
        CustomerEntity existing = get(id);
        repository.findByEmail(request.getEmail())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw ConflictException.emailInUse(request.getEmail());
                });
        existing.setName(request.getName());
        existing.setEmail(request.getEmail());
        existing.setPhone(request.getPhone());
        existing.setAddress(request.getAddress());
        existing.setLat(request.getLat());
        existing.setLng(request.getLng());
        return repository.save(existing);
    }

    @Transactional
    public CustomerEntity upsertProfile(CustomerProfileRequest request) {
        CustomerEntity customer = repository.findByEmail(request.email())
                .orElseGet(() -> CustomerEntity.builder()
                        .email(request.email())
                        .build());
        if (customer.getUserId() != null && request.userId() != null
                && !customer.getUserId().equals(request.userId())) {
            throw ConflictException.emailInUse(request.email());
        }
        customer.setName(request.name());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        customer.setAddress(request.address());
        customer.setLat(request.lat());
        customer.setLng(request.lng());
        customer.setUserId(request.userId());
        customer.setUserSubject(request.userSubject());
        return repository.save(customer);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    public CustomerEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }
}
