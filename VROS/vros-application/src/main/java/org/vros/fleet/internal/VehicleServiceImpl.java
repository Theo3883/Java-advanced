package org.vros.fleet.internal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.vros.fleet.api.VehicleService;
import org.vros.fleet.api.Vehicle;
import org.vros.fleet.internal.port.VehicleRepository;

import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@Service
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;

    @Override
    public Vehicle save(Vehicle vehicle) {
        return vehicleRepository.save(vehicle);
    }

    @Override
    public List<Vehicle> findAll() {
        return vehicleRepository.findAll();
    }

    @Override
    public Optional<Vehicle> findById(Long id) {
        return vehicleRepository.findById(id);
    }

    @Override
    public List<Vehicle> findAvailable() {
        return vehicleRepository.findByAvailableTrue();
    }

    @Override
    public List<Vehicle> findByDepot(Long depotId) {
        return vehicleRepository.findByDepotId(depotId);
    }

    @Override
    public List<Vehicle> findAvailableWithMinCapacity(int minCapacity) {
        return vehicleRepository.findAvailableWithMinCapacity(minCapacity);
    }

    @Override
    public int setAvailability(Long id, boolean available) {
        return vehicleRepository.updateAvailability(id, available);
    }

    @Override
    public void deleteById(Long id) {
        vehicleRepository.deleteById(id);
    }
}
