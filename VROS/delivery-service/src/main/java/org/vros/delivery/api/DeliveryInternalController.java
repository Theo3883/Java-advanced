package org.vros.delivery.api;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/deliveries")
@RequiredArgsConstructor
public class DeliveryInternalController {

    private final DeliveryService deliveryService;

    @GetMapping("/{id}")
    public DeliveryInternalResponse get(@PathVariable Long id) {
        return deliveryService.toInternal(deliveryService.get(id));
    }

    @GetMapping
    public List<DeliveryInternalResponse> list(@RequestParam(required = false) List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return deliveryService.findAll().stream().map(deliveryService::toInternal).toList();
        }
        return ids.stream()
                .map(deliveryService::get)
                .map(deliveryService::toInternal)
                .toList();
    }
}
