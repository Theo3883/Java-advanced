package org.vros.deliveryrequest.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.deliveryrequest.domain.DeliveryRequestConflictException;
import org.vros.deliveryrequest.domain.DeliveryRequestEntity;
import org.vros.deliveryrequest.domain.DeliveryRequestNotFoundException;
import org.vros.deliveryrequest.domain.DeliveryRequestRepository;
import org.vros.deliveryrequest.domain.DeliveryRequestStatus;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryRequestService {

    private final DeliveryRequestRepository repository;

    @Transactional
    public DeliveryRequestEntity create(CreateDeliveryRequest request) {
        DeliveryRequestEntity entity = DeliveryRequestEntity.builder()
                .customerId(request.customerId())
                .quantity(request.quantity())
                .latitude(request.latitude())
                .longitude(request.longitude())
                .notes(request.notes())
                .status(DeliveryRequestStatus.NEW)
                .build();
        return repository.save(entity);
    }

    public List<DeliveryRequestEntity> list(DeliveryRequestStatus status) {
        return status == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
    }

    public DeliveryRequestEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DeliveryRequestNotFoundException(id));
    }

    @Transactional
    public DeliveryRequestEntity cancel(Long id) {
        DeliveryRequestEntity entity = get(id);
        if (entity.getStatus() == DeliveryRequestStatus.CANCELLED) {
            throw new DeliveryRequestConflictException(
                    "Delivery request " + id + " is already cancelled");
        }
        entity.setStatus(DeliveryRequestStatus.CANCELLED);
        return repository.save(entity);
    }
}
