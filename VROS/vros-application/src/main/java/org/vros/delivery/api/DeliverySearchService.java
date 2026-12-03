package org.vros.delivery.api;

import org.vros.delivery.api.DeliveryCriteria;
import org.vros.delivery.api.Delivery;

import java.util.List;

/**
 * Criteria API-based dynamic search for deliveries.
 */
public interface DeliverySearchService {
    List<Delivery> search(DeliveryCriteria filter);
}
