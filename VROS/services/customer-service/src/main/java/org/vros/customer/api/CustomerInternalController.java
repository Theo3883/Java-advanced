package org.vros.customer.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.vros.platform.exception.ResourceNotFoundException;

import java.util.List;

/**
 * Service-to-service API. The gateway never routes /internal/**.
 */
@RestController
@RequestMapping("/internal/customers")
@RequiredArgsConstructor
public class CustomerInternalController {

    private final CustomerService customerService;

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) {
        return CustomerMapper.toResponse(customerService.get(id));
    }

    @GetMapping("/by-email")
    public CustomerResponse getByEmail(@RequestParam String email) {
        return customerService.findByEmail(email)
                .map(CustomerMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Customer with email " + email + " not found"));
    }

    @GetMapping
    public List<CustomerResponse> list(@RequestParam(required = false) List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return customerService.findAll().stream().map(CustomerMapper::toResponse).toList();
        }
        return ids.stream()
                .map(customerService::findById)
                .flatMap(java.util.Optional::stream)
                .map(CustomerMapper::toResponse)
                .toList();
    }

    @PostMapping("/upsert")
    public CustomerResponse upsert(@Valid @RequestBody CustomerProfileRequest request) {
        return CustomerMapper.toResponse(customerService.upsertProfile(request));
    }
}
