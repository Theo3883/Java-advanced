package org.vros.worker.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.vros.worker.distance.ResilientDistanceClient;

/**
 * Direct RestClient builder used outside the advanced cloud profile.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "vros.distance.discovery-enabled", havingValue = "false", matchIfMissing = true)
public class DefaultDistanceClientConfig {

    @Bean(ResilientDistanceClient.REST_CLIENT_BUILDER_BEAN)
    public RestClient.Builder distanceRestClientBuilder() {
        return RestClient.builder();
    }
}
