package org.vros.scenario.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.contracts.optimization.OptimizationProblem;
import org.vros.contracts.optimization.ProblemDelivery;
import org.vros.contracts.optimization.ProblemVehicle;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.exception.ResourceNotFoundException;
import org.vros.scenario.domain.ScenarioEntity;
import org.vros.scenario.domain.ScenarioRepository;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScenarioService {

    private final ScenarioRepository repository;
    private final ServiceClient fleetClient;
    private final ServiceClient deliveryClient;

    public List<ScenarioEntity> findAll() {
        return repository.findAll();
    }

    public ScenarioEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario", id));
    }

    public List<ScenarioEntity> search(String keyword) {
        return repository.findByNameContainingIgnoreCase(keyword);
    }

    @Transactional
    public ScenarioEntity create(ScenarioRequest request) {
        validateReferences(request.getVehicleIds(), request.getDeliveryIds());
        return repository.save(ScenarioEntity.builder()
                .name(request.getName())
                .vehicleIds(request.getVehicleIds() == null ? Set.of() : request.getVehicleIds())
                .deliveryIds(request.getDeliveryIds() == null ? Set.of() : request.getDeliveryIds())
                .build());
    }

    @Transactional
    public ScenarioEntity update(Long id, ScenarioRequest request) {
        ScenarioEntity existing = get(id);
        validateReferences(request.getVehicleIds(), request.getDeliveryIds());
        existing.setName(request.getName());
        existing.setVehicleIds(request.getVehicleIds() == null ? Set.of() : request.getVehicleIds());
        existing.setDeliveryIds(request.getDeliveryIds() == null ? Set.of() : request.getDeliveryIds());
        return repository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    public OptimizationProblem buildProblem(Long scenarioId) {
        ScenarioEntity scenario = get(scenarioId);
        List<ProblemVehicle> vehicles = scenario.getVehicleIds().stream()
                .map(id -> fleetClient.get("/internal/vehicles/" + id, ProblemVehicle.class, null))
                .toList();
        List<ProblemDelivery> deliveries = scenario.getDeliveryIds().stream()
                .map(id -> deliveryClient.get("/internal/deliveries/" + id, ProblemDelivery.class, null))
                .toList();
        return new OptimizationProblem(scenario.getId(), scenario.getName(), vehicles, deliveries);
    }

    private void validateReferences(Set<Long> vehicleIds, Set<Long> deliveryIds) {
        if (vehicleIds != null) {
            vehicleIds.forEach(id -> fleetClient.get("/internal/vehicles/" + id, ProblemVehicle.class, null));
        }
        if (deliveryIds != null) {
            deliveryIds.forEach(id -> deliveryClient.get("/internal/deliveries/" + id, ProblemDelivery.class, null));
        }
    }
}
