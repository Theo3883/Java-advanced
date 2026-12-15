package org.vros.identity.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.client.ServiceClientFactory;

@Configuration
public class IdentityClientConfig {

    @Bean
    public ServiceClient customerClient(ServiceClientFactory factory,
                                        @Value("${vros.customer.base-url}") String baseUrl) {
        return factory.create("customer-service", baseUrl);
    }
}
