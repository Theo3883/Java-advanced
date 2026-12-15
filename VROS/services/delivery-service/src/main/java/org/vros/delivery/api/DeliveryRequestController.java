package org.vros.delivery.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.vros.delivery.domain.DeliveryRequestStatus;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(path = "/api/v1/delivery-requests", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class DeliveryRequestController {

    private final DeliveryRequestService service;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeliveryRequestResponse> create(
            @Valid @RequestBody CreateDeliveryRequest request) {
        var created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(DeliveryRequestResponse.from(created));
    }

    @GetMapping
    public List<DeliveryRequestResponse> list(@RequestParam(required = false) DeliveryRequestStatus status) {
        return service.list(status).stream().map(DeliveryRequestResponse::from).toList();
    }

    @GetMapping("/{id}")
    public DeliveryRequestResponse get(@PathVariable Long id) {
        return DeliveryRequestResponse.from(service.get(id));
    }

    @PostMapping("/{id}/cancel")
    public DeliveryRequestResponse cancel(@PathVariable Long id) {
        return DeliveryRequestResponse.from(service.cancel(id));
    }
}
