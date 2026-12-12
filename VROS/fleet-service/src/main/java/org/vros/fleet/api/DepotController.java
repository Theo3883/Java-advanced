package org.vros.fleet.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(path = "/api/v1/depots", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class DepotController {

    private final FleetService fleetService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public List<DepotResponse> getAll() {
        return fleetService.findAllDepots().stream().map(FleetMapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public DepotResponse getById(@PathVariable Long id) {
        return FleetMapper.toResponse(fleetService.getDepot(id));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DepotResponse> create(@Valid @RequestBody DepotRequest request) {
        var saved = fleetService.createDepot(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(FleetMapper.toResponse(saved));
    }
}
