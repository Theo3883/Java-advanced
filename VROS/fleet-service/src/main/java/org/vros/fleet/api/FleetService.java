package org.vros.fleet.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.fleet.domain.*;
import org.vros.platform.exception.ConflictException;
import org.vros.platform.exception.ResourceNotFoundException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FleetService {

    private final VehicleRepository vehicleRepository;
    private final DepotRepository depotRepository;
    private final DriverRepository driverRepository;

    public List<VehicleEntity> findAllVehicles() {
        return vehicleRepository.findAll();
    }

    public List<VehicleEntity> findAvailableVehicles() {
        return vehicleRepository.findByAvailableTrue();
    }

    public VehicleEntity getVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    @Transactional
    public VehicleEntity createVehicle(VehicleRequest request) {
        DepotEntity depot = resolveDepot(request.getDepotId());
        DriverEntity driver = resolveDriver(request.getDriverId());
        return vehicleRepository.save(VehicleEntity.builder()
                .name(request.getName())
                .capacity(request.getCapacity())
                .available(request.isAvailable())
                .depot(depot)
                .driver(driver)
                .build());
    }

    @Transactional
    public VehicleEntity updateVehicle(Long id, VehicleRequest request) {
        VehicleEntity existing = getVehicle(id);
        existing.setName(request.getName());
        existing.setCapacity(request.getCapacity());
        existing.setAvailable(request.isAvailable());
        if (request.getDepotId() != null) {
            existing.setDepot(resolveDepot(request.getDepotId()));
        }
        existing.setDriver(resolveDriver(request.getDriverId()));
        return vehicleRepository.save(existing);
    }

    @Transactional
    public void deleteVehicle(Long id) {
        vehicleRepository.delete(getVehicle(id));
    }

    public List<DepotEntity> findAllDepots() {
        return depotRepository.findAll();
    }

    public DepotEntity getDepot(Long id) {
        return depotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Depot", id));
    }

    @Transactional
    public DepotEntity createDepot(DepotRequest request) {
        return depotRepository.save(DepotEntity.builder()
                .name(request.getName())
                .lat(request.getLat())
                .lng(request.getLng())
                .build());
    }

    public List<DriverEntity> findAllDrivers() {
        return driverRepository.findAll();
    }

    public DriverEntity getDriver(Long id) {
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver", id));
    }

    @Transactional
    public DriverEntity createDriver(DriverRequest request) {
        driverRepository.findByEmail(request.getEmail()).ifPresent(existing -> {
            throw ConflictException.emailInUse(request.getEmail());
        });
        return driverRepository.save(DriverEntity.builder()
                .name(request.getName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .userSubject(request.getUserSubject())
                .build());
    }

    private DepotEntity resolveDepot(Long depotId) {
        if (depotId != null) {
            return getDepot(depotId);
        }
        return depotRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No depot available in fleet service"));
    }

    private DriverEntity resolveDriver(Long driverId) {
        return driverId == null ? null : getDriver(driverId);
    }
}
