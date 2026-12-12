package org.vros.worker.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;
import org.vros.worker.distance.ResilientDistanceClient;

/**
 * Load-balanced HTTP client for the advanced cloud profile.
 *
 * <p>The default profile keeps the direct {@code vros.distance.base-url}; when discovery is
 * enabled the same client resolves {@code http://vros-distance-service} through Eureka instead
 * of using a fixed host and port.</p>
 *
 * <p>The plain {@link Primary} builder is kept for Eureka's own HTTP client. Our distance client
 * selects the {@code @LoadBalanced} builder through the
 * {@link ResilientDistanceClient#REST_CLIENT_BUILDER_BEAN} qualifier.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "vros.distance.discovery-enabled", havingValue = "true")
public class LoadBalancedDistanceClientConfig {

    @Bean
    @Primary
    public RestClient.Builder infrastructureRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean(ResilientDistanceClient.REST_CLIENT_BUILDER_BEAN)
    @LoadBalanced
    public RestClient.Builder loadBalancedDistanceRestClientBuilder() {
        return RestClient.builder();
    }
}
