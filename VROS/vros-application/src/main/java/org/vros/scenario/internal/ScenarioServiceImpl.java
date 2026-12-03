package org.vros.scenario.internal;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.delivery.api.Delivery;
import org.vros.delivery.api.DeliveryService;
import org.vros.fleet.api.Vehicle;
import org.vros.fleet.api.VehicleService;
import org.vros.scenario.api.Scenario;
import org.vros.scenario.api.ScenarioCreatedEvent;
import org.vros.scenario.api.ScenarioService;
import org.vros.scenario.internal.port.ScenarioRepository;
import org.vros.shared.exception.ResourceNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@Service
public class ScenarioServiceImpl implements ScenarioService {

    private final ScenarioRepository repo;
    private final DeliveryService deliveryService;
    private final VehicleService vehicleService;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public Scenario save(Scenario scenario) {
        validateAssociations(scenario);
        boolean isNew = scenario.getId() == null;
        Scenario saved = repo.save(scenario);
        if (isNew) {
            events.publishEvent(new ScenarioCreatedEvent(saved.getId(), saved.getName(), Instant.now()));
        }
        return saved;
    }

    @Override
    public List<Scenario> findAll() {
        return repo.findAll();
    }

    @Override
    public Optional<Scenario> findById(Long id) {
        return repo.findById(id);
    }

    @Override
    public Optional<Scenario> findByIdWithAssociations(Long id) {
        return repo.findByIdWithAssociations(id);
    }

    @Override
    public List<Scenario> searchByName(String keyword) {
        return repo.findByNameContainingIgnoreCase(keyword);
    }

    @Override
    @Transactional
    public Scenario update(Long id, Scenario updated) {
        Scenario existing = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario", id));
        validateAssociations(updated);
        existing.setName(updated.getName());
        existing.setVehicles(updated.getVehicles());
        existing.setDeliveries(updated.getDeliveries());
        return repo.save(existing);
    }

    @Override
    public void deleteById(Long id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Scenario", id);
        }
        repo.deleteById(id);
    }

    private void validateAssociations(Scenario scenario) {
        if (scenario.getDeliveries() != null) {
            for (Delivery delivery : scenario.getDeliveries()) {
                if (delivery.getId() != null && deliveryService.findById(delivery.getId()).isEmpty()) {
                    throw new ResourceNotFoundException("Delivery", delivery.getId());
                }
            }
        }
        if (scenario.getVehicles() != null) {
            for (Vehicle vehicle : scenario.getVehicles()) {
                if (vehicle.getId() != null && vehicleService.findById(vehicle.getId()).isEmpty()) {
                    throw new ResourceNotFoundException("Vehicle", vehicle.getId());
                }
            }
        }
    }
}
