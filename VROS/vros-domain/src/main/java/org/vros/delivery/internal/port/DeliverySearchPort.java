package org.vros.delivery.internal.port;

import org.vros.delivery.api.Delivery;
import org.vros.delivery.api.DeliveryCriteria;

import java.util.List;

public interface DeliverySearchPort {

    List<Delivery> search(DeliveryCriteria criteria);
}
