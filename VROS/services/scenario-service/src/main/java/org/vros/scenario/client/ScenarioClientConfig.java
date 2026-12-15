package org.vros.scenario.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.client.ServiceClientFactory;

@Configuration
public class ScenarioClientConfig {

    @Bean
    public ServiceClient fleetClient(ServiceClientFactory factory,
                                     @Value("${vros.fleet.base-url}") String baseUrl) {
        return factory.create("fleet-service", baseUrl);
    }

    @Bean
    public ServiceClient deliveryClient(ServiceClientFactory factory,
                                        @Value("${vros.delivery.base-url}") String baseUrl) {
        return factory.create("delivery-service", baseUrl);
    }
}
