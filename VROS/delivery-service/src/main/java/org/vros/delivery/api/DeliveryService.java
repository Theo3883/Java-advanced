package org.vros.delivery.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.delivery.client.CustomerInfo;
import org.vros.delivery.client.DriverInfo;
import org.vros.delivery.domain.DeliveryEntity;
import org.vros.delivery.domain.DeliveryRepository;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.exception.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryService {

    private final DeliveryRepository repository;
    private final ServiceClient customerClient;
    private final ServiceClient fleetClient;

    public List<DeliveryEntity> findAll() {
        return repository.findAll();
    }

    public DeliveryEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", id));
    }

    public List<DeliveryEntity> findByCustomer(Long customerId) {
        return repository.findByCustomerIdOrderByTimestampDesc(customerId);
    }

    @Transactional
    public DeliveryEntity create(DeliveryRequest request) {
        CustomerInfo customer = loadCustomer(request.getCustomerId());
        DriverInfo driver = loadDriver(request.getAssignedDriverId());
        return repository.save(DeliveryEntity.builder()
                .customerId(customer.id())
                .customerName(customer.name())
                .customerLat(customer.lat())
                .customerLng(customer.lng())
                .customerUserSubject(customer.userSubject())
                .assignedDriverId(driver == null ? null : driver.id())
                .assignedDriverName(driver == null ? null : driver.name())
                .assignedDriverUserSubject(driver == null ? null : driver.userSubject())
                .quantity(request.getQuantity())
                .notes(request.getNotes())
                .timestamp(request.getTimestamp() == null ? LocalDateTime.now() : request.getTimestamp())
                .build());
    }

    @Transactional
    public DeliveryEntity update(Long id, DeliveryRequest request) {
        DeliveryEntity existing = get(id);
        CustomerInfo customer = loadCustomer(request.getCustomerId());
        DriverInfo driver = loadDriver(request.getAssignedDriverId());
        existing.setCustomerId(customer.id());
        existing.setCustomerName(customer.name());
        existing.setCustomerLat(customer.lat());
        existing.setCustomerLng(customer.lng());
        existing.setCustomerUserSubject(customer.userSubject());
        existing.setAssignedDriverId(driver == null ? null : driver.id());
        existing.setAssignedDriverName(driver == null ? null : driver.name());
        existing.setAssignedDriverUserSubject(driver == null ? null : driver.userSubject());
        existing.setQuantity(request.getQuantity());
        existing.setNotes(request.getNotes());
        if (request.getTimestamp() != null) {
            existing.setTimestamp(request.getTimestamp());
        }
        return repository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    public DeliveryInternalResponse toInternal(DeliveryEntity delivery) {
        return DeliveryInternalResponse.builder()
                .id(delivery.getId())
                .customerId(delivery.getCustomerId())
                .customerName(delivery.getCustomerName())
                .lat(delivery.getCustomerLat() == null ? 0 : delivery.getCustomerLat())
                .lng(delivery.getCustomerLng() == null ? 0 : delivery.getCustomerLng())
                .quantity(delivery.getQuantity())
                .assignedDriverId(delivery.getAssignedDriverId())
                .assignedDriverName(delivery.getAssignedDriverName())
                .build();
    }

    private CustomerInfo loadCustomer(Long customerId) {
        return customerClient.get("/internal/customers/" + customerId, CustomerInfo.class, null);
    }

    private DriverInfo loadDriver(Long driverId) {
        if (driverId == null) {
            return null;
        }
        return fleetClient.get("/internal/drivers/" + driverId, DriverInfo.class, null);
    }
}
