package org.vros.optimization.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.client.ServiceClientFactory;

@Configuration
public class OptimizationClientConfig {

    @Bean
    public ServiceClient scenarioClient(ServiceClientFactory factory,
                                        @Value("${vros.scenario.base-url}") String baseUrl) {
        return factory.create("scenario-service", baseUrl);
    }
}
