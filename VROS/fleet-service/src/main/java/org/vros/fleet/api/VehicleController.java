package org.vros.fleet.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.vros.fleet.domain.VehicleEntity;
import org.vros.platform.exception.ResourceNotFoundException;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(path = "/api/v1/vehicles", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class VehicleController {

    private final FleetService fleetService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public List<VehicleResponse> getAll() {
        return fleetService.findAllVehicles().stream().map(FleetMapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public VehicleResponse getById(@PathVariable Long id) {
        return FleetMapper.toResponse(fleetService.getVehicle(id));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('ADMIN','DRIVER')")
    public List<VehicleResponse> getAvailable() {
        return fleetService.findAvailableVehicles().stream().map(FleetMapper::toResponse).toList();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<VehicleResponse> create(@Valid @RequestBody VehicleRequest request) {
        VehicleEntity saved = fleetService.createVehicle(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(FleetMapper.toResponse(saved));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN') or (hasRole('DRIVER') and @ownershipChecker.isVehicleDriver(authentication, #id))")
    public VehicleResponse update(@PathVariable Long id, @Valid @RequestBody VehicleRequest request) {
        return FleetMapper.toResponse(fleetService.updateVehicle(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!vehicleExists(id)) {
            throw new ResourceNotFoundException("Vehicle", id);
        }
        fleetService.deleteVehicle(id);
        return ResponseEntity.noContent().build();
    }

    private boolean vehicleExists(Long id) {
        try {
            fleetService.getVehicle(id);
            return true;
        } catch (ResourceNotFoundException ex) {
            return false;
        }
    }
}
