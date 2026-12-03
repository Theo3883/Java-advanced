package org.vros.delivery.internal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.vros.delivery.api.DeliverySearchService;
import org.vros.delivery.api.Delivery;
import org.vros.delivery.api.DeliveryCriteria;
import org.vros.delivery.internal.port.DeliverySearchPort;

import java.util.List;

@RequiredArgsConstructor
@Service
public class DeliverySearchServiceImpl implements DeliverySearchService {

    private final DeliverySearchPort deliverySearchPort;

    @Override
    public List<Delivery> search(DeliveryCriteria criteria) {
        return deliverySearchPort.search(criteria);
    }
}
