package org.vros.delivery.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.vros.delivery.domain.DeliveryEntity;
import org.vros.platform.exception.ResourceNotFoundException;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(path = "/api/v1/deliveries", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryService deliveryService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<DeliveryResponse> getAll() {
        return deliveryService.findAll().stream().map(DeliveryMapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @ownershipChecker.isDeliveryOwner(authentication, #id) "
            + "or @ownershipChecker.isDeliveryDriver(authentication, #id)")
    public DeliveryResponse getById(@PathVariable Long id) {
        return DeliveryMapper.toResponse(deliveryService.get(id));
    }

    @GetMapping("/customer/{customerId}")
    @PreAuthorize("hasRole('ADMIN') or @ownershipChecker.isCustomerOwner(authentication, #customerId)")
    public List<DeliveryResponse> getByCustomer(@PathVariable Long customerId) {
        return deliveryService.findByCustomer(customerId).stream()
                .map(DeliveryMapper::toResponse)
                .toList();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN') or (hasRole('CUSTOMER') and "
            + "@ownershipChecker.isCustomerOwner(authentication, #request.customerId))")
    public ResponseEntity<DeliveryResponse> create(@Valid @RequestBody DeliveryRequest request) {
        DeliveryEntity saved = deliveryService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(DeliveryMapper.toResponse(saved));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN') or @ownershipChecker.isDeliveryDriver(authentication, #id)")
    public DeliveryResponse update(@PathVariable Long id, @Valid @RequestBody DeliveryRequest request) {
        return DeliveryMapper.toResponse(deliveryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (deliveryService.findAll().stream().noneMatch(d -> d.getId().equals(id))) {
            throw new ResourceNotFoundException("Delivery", id);
        }
        deliveryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
