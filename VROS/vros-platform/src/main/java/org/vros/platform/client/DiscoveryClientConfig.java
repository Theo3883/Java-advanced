package org.vros.platform.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;

/**
 * Provides a load-balanced {@link RestClient.Builder} for the advanced cloud profile.
 *
 * <p>When {@code vros.client.discovery-enabled=true}, service base URLs such as
 * {@code http://customer-service} are resolved through Eureka and Spring Cloud LoadBalancer.
 * The default profile keeps using the regular Boot builder and direct HTTP URLs, so the base
 * stack does not depend on a discovery server.</p>
 *
 * <p>The plain {@link Primary} builder is intentionally kept for infrastructure clients such as
 * Eureka itself. Without it, our {@code @LoadBalanced} builder would be the only candidate and
 * Eureka would try to load-balance its own registration URL ({@code localhost}), failing with
 * "No instances available for localhost". VROS service clients opt in to the load-balanced
 * builder through the {@link ServiceClientFactory#REST_CLIENT_BUILDER_BEAN} qualifier.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "vros.client.discovery-enabled", havingValue = "true")
public class DiscoveryClientConfig {

    @Bean
    @Primary
    public RestClient.Builder infrastructureRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean(ServiceClientFactory.REST_CLIENT_BUILDER_BEAN)
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}
