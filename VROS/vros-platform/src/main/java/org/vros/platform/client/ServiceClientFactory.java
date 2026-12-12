package org.vros.platform.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component
public class ServiceClientFactory {

    /**
     * Bean name of the builder used for service-to-service calls. The default profile resolves
     * it to a plain builder; the cloud profile resolves it to the {@code @LoadBalanced} builder.
     */
    public static final String REST_CLIENT_BUILDER_BEAN = "vrosServiceRestClientBuilder";

    private final RestClient.Builder restClientBuilder;
    private final Duration connectTimeout;
    private final Duration readTimeout;
    private final int retryMaxAttempts;
    private final Duration retryWait;
    private final float circuitFailureRate;
    private final int circuitMinimumCalls;
    private final Duration circuitOpenWait;
    private final int bulkheadMaxConcurrent;
    private final int rateLimitForPeriod;
    private final Duration rateLimitRefresh;
    private final String internalToken;

    public ServiceClientFactory(
            @Qualifier(REST_CLIENT_BUILDER_BEAN) RestClient.Builder restClientBuilder,
            @Value("${vros.client.connect-timeout:500ms}") Duration connectTimeout,
            @Value("${vros.client.read-timeout:2s}") Duration readTimeout,
            @Value("${vros.client.retry-max-attempts:3}") int retryMaxAttempts,
            @Value("${vros.client.retry-wait:200ms}") Duration retryWait,
            @Value("${vros.client.circuit-failure-rate:50}") float circuitFailureRate,
            @Value("${vros.client.circuit-min-calls:5}") int circuitMinimumCalls,
            @Value("${vros.client.circuit-open-wait:5s}") Duration circuitOpenWait,
            @Value("${vros.client.bulkhead-max-concurrent:8}") int bulkheadMaxConcurrent,
            @Value("${vros.client.rate-limit-for-period:50}") int rateLimitForPeriod,
            @Value("${vros.client.rate-limit-refresh:1s}") Duration rateLimitRefresh,
            @Value("${vros.security.internal-token:}") String internalToken) {
        this.restClientBuilder = restClientBuilder;
        this.connectTimeout = connectTimeout;
        this.readTimeout = readTimeout;
        this.retryMaxAttempts = retryMaxAttempts;
        this.retryWait = retryWait;
        this.circuitFailureRate = circuitFailureRate;
        this.circuitMinimumCalls = circuitMinimumCalls;
        this.circuitOpenWait = circuitOpenWait;
        this.bulkheadMaxConcurrent = bulkheadMaxConcurrent;
        this.rateLimitForPeriod = rateLimitForPeriod;
        this.rateLimitRefresh = rateLimitRefresh;
        this.internalToken = internalToken;
    }

    public ServiceClient create(String serviceName, String baseUrl) {
        return new ServiceClient(
                serviceName,
                baseUrl,
                restClientBuilder,
                connectTimeout,
                readTimeout,
                retryMaxAttempts,
                retryWait,
                circuitFailureRate,
                circuitMinimumCalls,
                circuitOpenWait,
                bulkheadMaxConcurrent,
                rateLimitForPeriod,
                rateLimitRefresh,
                internalToken);
    }
}
