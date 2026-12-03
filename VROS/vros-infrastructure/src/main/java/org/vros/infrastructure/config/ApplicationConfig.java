package org.vros.infrastructure.config;

import org.vros.customer.api.CustomerService;
import org.vros.customer.internal.CustomerServiceImpl;
import org.vros.customer.internal.port.CustomerRepository;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.delivery.api.DeliverySearchService;
import org.vros.delivery.api.DeliveryService;
import org.vros.delivery.internal.DeliverySearchServiceImpl;
import org.vros.delivery.internal.DeliveryServiceImpl;
import org.vros.delivery.internal.port.DeliveryRepository;
import org.vros.delivery.internal.port.DeliverySearchPort;
import org.vros.fleet.api.DepotService;
import org.vros.fleet.api.DriverService;
import org.vros.fleet.api.VehicleService;
import org.vros.fleet.internal.DepotServiceImpl;
import org.vros.fleet.internal.DriverServiceImpl;
import org.vros.fleet.internal.VehicleServiceImpl;
import org.vros.fleet.internal.port.DepotRepository;
import org.vros.fleet.internal.port.DriverRepository;
import org.vros.fleet.internal.port.VehicleRepository;
import org.vros.optimization.api.OptimizationEventPublisher;
import org.vros.optimization.api.OptimizationJob;
import org.vros.optimization.api.OptimizationProgressNotifier;
import org.vros.optimization.api.OptimizationService;
import org.vros.optimization.internal.OptimizationServiceImpl;
import org.vros.optimization.internal.port.OptimizationJobRepository;
import org.vros.optimization.internal.port.OptimizationProblemRepository;
import org.vros.optimization.internal.port.OptimizationSolutionRepository;
import org.vros.scenario.api.ScenarioService;
import org.vros.scenario.internal.ScenarioServiceImpl;
import org.vros.scenario.internal.port.ScenarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationConfig {

    @Bean
    public CustomerService customerService(CustomerRepository customerRepository) {
        return new CustomerServiceImpl(customerRepository);
    }

    @Bean
    public DeliveryService deliveryService(DeliveryRepository deliveryRepository) {
        return new DeliveryServiceImpl(deliveryRepository);
    }

    @Bean
    public DeliverySearchService deliverySearchService(DeliverySearchPort deliverySearchPort) {
        return new DeliverySearchServiceImpl(deliverySearchPort);
    }

    @Bean
    public DepotService depotService(DepotRepository depotRepository) {
        return new DepotServiceImpl(depotRepository);
    }

    @Bean
    public DriverService driverService(DriverRepository driverRepository) {
        return new DriverServiceImpl(driverRepository);
    }

    @Bean
    public ScenarioService scenarioService(ScenarioRepository scenarioRepository) {
        return new ScenarioServiceImpl(scenarioRepository);
    }

    @Bean
    public VehicleService vehicleService(VehicleRepository vehicleRepository) {
        return new VehicleServiceImpl(vehicleRepository);
    }

    @Bean
    public OptimizationService optimizationService(
            OptimizationJobRepository jobRepository,
            OptimizationSolutionRepository solutionRepository,
            OptimizationProblemRepository problemRepository,
            OptimizationEventPublisher eventPublisher,
            OptimizationProgressNotifier progressNotifier) {
        return new OptimizationServiceImpl(
                jobRepository, solutionRepository, problemRepository, eventPublisher, progressNotifier);
    }

    /**
     * Fallback notifier for non-web slices and tests. The STOMP broadcaster in the API module is
     * marked {@code @Primary}, so the WebSocket implementation wins when it is present.
     */
    @Bean
    public OptimizationProgressNotifier noOpOptimizationProgressNotifier() {
        return new OptimizationProgressNotifier() {
            @Override
            public void notifyProgress(OptimizationProgressEvent event) {
                // no-op
            }

            @Override
            public void notifyTerminal(OptimizationJob job) {
                // no-op
            }
        };
    }
}
