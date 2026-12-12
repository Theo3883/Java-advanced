package org.vros.platform.client;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.functions.CheckedSupplier;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.vros.platform.exception.ResourceNotFoundException;
import org.vros.platform.exception.ServiceUnavailableException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Small resilient REST client used by service-to-service adapters.
 *
 * <p>Order: rate limiter, bulkhead, circuit breaker, retry, then the HTTP call. The HTTP
 * request factory applies connect/read timeouts. The fallback is deliberately left to the
 * caller so a read can use a cache and a write can fail fast.</p>
 */
public class ServiceClient {

    private final String serviceName;
    private final RestClient restClient;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;
    private final Bulkhead bulkhead;
    private final RateLimiter rateLimiter;
    private final String internalToken;

    public ServiceClient(String serviceName,
                         String baseUrl,
                         RestClient.Builder restClientBuilder,
                         Duration connectTimeout,
                         Duration readTimeout,
                         int retryMaxAttempts,
                         Duration retryWait,
                         float circuitFailureRate,
                         int circuitMinimumCalls,
                         Duration circuitOpenWait,
                         int bulkheadMaxConcurrent,
                         int rateLimitForPeriod,
                         Duration rateLimitRefresh,
                         String internalToken) {
        this.serviceName = serviceName;
        this.internalToken = internalToken;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = restClientBuilder.clone()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();

        this.retry = Retry.of(serviceName, RetryConfig.custom()
                .maxAttempts(retryMaxAttempts)
                .waitDuration(retryWait)
                .retryOnException(ServiceClient::isRetryable)
                .build());

        this.circuitBreaker = CircuitBreaker.of(serviceName, CircuitBreakerConfig.custom()
                .failureRateThreshold(circuitFailureRate)
                .minimumNumberOfCalls(circuitMinimumCalls)
                .slidingWindowSize(Math.max(circuitMinimumCalls, 10))
                .waitDurationInOpenState(circuitOpenWait)
                .permittedNumberOfCallsInHalfOpenState(1)
                .build());

        this.bulkhead = Bulkhead.of(serviceName, BulkheadConfig.custom()
                .maxConcurrentCalls(bulkheadMaxConcurrent)
                .maxWaitDuration(Duration.ZERO)
                .build());

        this.rateLimiter = RateLimiter.of(serviceName, RateLimiterConfig.custom()
                .limitForPeriod(rateLimitForPeriod)
                .limitRefreshPeriod(rateLimitRefresh)
                .timeoutDuration(Duration.ZERO)
                .build());
    }

    public <T> T get(String path, Class<T> type, String bearerToken) {
        return execute(() -> restClient.get()
                .uri(path)
                .headers(headers -> applyHeaders(headers, bearerToken))
                .retrieve()
                .body(type));
    }

    public <T> List<T> getList(String path, ParameterizedTypeReference<List<T>> type, String bearerToken) {
        return execute(() -> restClient.get()
                .uri(path)
                .headers(headers -> applyHeaders(headers, bearerToken))
                .retrieve()
                .body(type));
    }

    public <T> T post(String path, Object body, Class<T> type, String bearerToken) {
        return execute(() -> restClient.post()
                .uri(path)
                .headers(headers -> applyHeaders(headers, bearerToken))
                .body(body)
                .retrieve()
                .body(type));
    }

    public void delete(String path, String bearerToken) {
        execute(() -> {
            restClient.delete()
                    .uri(path)
                    .headers(headers -> applyHeaders(headers, bearerToken))
                    .retrieve()
                    .toBodilessEntity();
            return null;
        });
    }

    private void applyHeaders(HttpHeaders headers, String bearerToken) {
        if (bearerToken != null && !bearerToken.isBlank()) {
            headers.setBearerAuth(bearerToken);
        }
        if (internalToken != null && !internalToken.isBlank()) {
            headers.set("X-Vros-Internal-Token", internalToken);
        }
    }

    private <T> T execute(Supplier<T> call) {
        CheckedSupplier<T> decorated = call::get;
        decorated = Retry.decorateCheckedSupplier(retry, decorated);
        decorated = CircuitBreaker.decorateCheckedSupplier(circuitBreaker, decorated);
        decorated = Bulkhead.decorateCheckedSupplier(bulkhead, decorated);
        decorated = RateLimiter.decorateCheckedSupplier(rateLimiter, decorated);
        try {
            return decorated.get();
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Remote resource not found: " + ex.getResponseBodyAsString());
        } catch (HttpClientErrorException ex) {
            throw new ServiceUnavailableException(
                    serviceName + " rejected the request with status " + ex.getStatusCode().value(), ex);
        } catch (HttpServerErrorException ex) {
            throw new ServiceUnavailableException(serviceName, ex);
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException(serviceName, ex);
        } catch (Throwable ex) {
            throw new ServiceUnavailableException(serviceName, ex);
        }
    }

    private static boolean isRetryable(Throwable throwable) {
        if (throwable instanceof HttpClientErrorException) {
            return false;
        }
        return throwable instanceof RestClientException
                || throwable instanceof java.io.IOException
                || throwable instanceof java.util.concurrent.TimeoutException;
    }

    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }
}
