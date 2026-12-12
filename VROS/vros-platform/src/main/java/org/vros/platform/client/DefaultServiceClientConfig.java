package org.vros.platform.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Default (non-discovery) RestClient builder for service-to-service calls.
 *
 * <p>Boot's RestClient auto-configuration is not on the runtime classpath of every service, so
 * the platform supplies the builder explicitly. The cloud profile replaces it with the
 * load-balanced variant from {@link DiscoveryClientConfig}.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "vros.client.discovery-enabled", havingValue = "false", matchIfMissing = true)
public class DefaultServiceClientConfig {

    @Bean(ServiceClientFactory.REST_CLIENT_BUILDER_BEAN)
    public RestClient.Builder serviceRestClientBuilder() {
        return RestClient.builder();
    }
}
