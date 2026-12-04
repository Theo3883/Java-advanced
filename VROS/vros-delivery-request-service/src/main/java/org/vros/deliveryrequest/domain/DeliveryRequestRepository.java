package org.vros.deliveryrequest.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryRequestRepository extends JpaRepository<DeliveryRequestEntity, Long> {

    List<DeliveryRequestEntity> findAllByOrderByCreatedAtDesc();

    List<DeliveryRequestEntity> findByStatusOrderByCreatedAtDesc(DeliveryRequestStatus status);
}
