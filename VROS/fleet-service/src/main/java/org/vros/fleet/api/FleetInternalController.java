package org.vros.fleet.api;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class FleetInternalController {

    private final FleetService fleetService;

    @GetMapping("/vehicles/{id}")
    public VehicleResponse getVehicle(@PathVariable Long id) {
        return FleetMapper.toResponse(fleetService.getVehicle(id));
    }

    @GetMapping("/vehicles")
    public List<VehicleResponse> getVehicles(@RequestParam(required = false) List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return fleetService.findAllVehicles().stream().map(FleetMapper::toResponse).toList();
        }
        return ids.stream()
                .map(fleetService::getVehicle)
                .map(FleetMapper::toResponse)
                .toList();
    }

    @GetMapping("/drivers/{id}")
    public DriverResponse getDriver(@PathVariable Long id) {
        return FleetMapper.toResponse(fleetService.getDriver(id));
    }

    @GetMapping("/depots/{id}")
    public DepotResponse getDepot(@PathVariable Long id) {
        return FleetMapper.toResponse(fleetService.getDepot(id));
    }
}
