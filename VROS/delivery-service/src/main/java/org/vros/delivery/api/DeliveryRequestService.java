package org.vros.delivery.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.delivery.domain.DeliveryRequestEntity;
import org.vros.delivery.domain.DeliveryRequestRepository;
import org.vros.delivery.domain.DeliveryRequestStatus;
import org.vros.platform.exception.ConflictException;
import org.vros.platform.exception.ResourceNotFoundException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryRequestService {

    private final DeliveryRequestRepository repository;

    @Transactional
    public DeliveryRequestEntity create(CreateDeliveryRequest request) {
        return repository.save(DeliveryRequestEntity.builder()
                .customerId(request.customerId())
                .quantity(request.quantity())
                .latitude(request.latitude())
                .longitude(request.longitude())
                .notes(request.notes())
                .status(DeliveryRequestStatus.NEW)
                .build());
    }

    public List<DeliveryRequestEntity> list(DeliveryRequestStatus status) {
        return status == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
    }

    public DeliveryRequestEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery request", id));
    }

    @Transactional
    public DeliveryRequestEntity cancel(Long id) {
        DeliveryRequestEntity entity = get(id);
        if (entity.getStatus() == DeliveryRequestStatus.CANCELLED) {
            throw new ConflictException("Delivery request " + id + " is already cancelled");
        }
        entity.setStatus(DeliveryRequestStatus.CANCELLED);
        return repository.save(entity);
    }
}
