package org.vros.delivery.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryRepository extends JpaRepository<DeliveryEntity, Long> {
    List<DeliveryEntity> findByCustomerIdOrderByTimestampDesc(Long customerId);
}
