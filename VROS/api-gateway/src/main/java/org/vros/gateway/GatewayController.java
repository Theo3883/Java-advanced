package org.vros.gateway;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight reverse proxy. Route selection is prefix-based; the gateway keeps the
 * original path so clients and the dashboard do not need to know service ports.
 */
@Slf4j
@RestController
@Profile("!scg")
public class GatewayController {

    private final RestClient restClient;
    private final Map<String, String> routes;

    public GatewayController(
            RestClient gatewayRestClient,
            @Value("${vros.gateway.identity-url}") String identityUrl,
            @Value("${vros.gateway.customer-url}") String customerUrl,
            @Value("${vros.gateway.fleet-url}") String fleetUrl,
            @Value("${vros.gateway.delivery-url}") String deliveryUrl,
            @Value("${vros.gateway.scenario-url}") String scenarioUrl,
            @Value("${vros.gateway.optimization-url}") String optimizationUrl,
            @Value("${vros.gateway.distance-url}") String distanceUrl,
            @Value("${vros.gateway.worker-url}") String workerUrl) {
        this.restClient = gatewayRestClient;
        this.routes = new LinkedHashMap<>();
        // Most specific prefixes first.
        this.routes.put("/api/v1/worker", workerUrl);
        this.routes.put("/api/v1/distance", distanceUrl);
        this.routes.put("/api/v1/delivery-requests", deliveryUrl);
        this.routes.put("/api/v1/deliveries", deliveryUrl);
        this.routes.put("/api/v1/customers", customerUrl);
        this.routes.put("/api/v1/vehicles", fleetUrl);
        this.routes.put("/api/v1/depots", fleetUrl);
        this.routes.put("/api/v1/drivers", fleetUrl);
        this.routes.put("/api/v1/scenarios", scenarioUrl);
        this.routes.put("/api/v1/optimization", optimizationUrl);
        this.routes.put("/api/v1/users", identityUrl);
    }

    @RequestMapping("/api/v1/**")
    public ResponseEntity<byte[]> proxy(HttpServletRequest request,
                                        @RequestBody(required = false) byte[] body) {
        String path = request.getRequestURI();
        String baseUrl = resolve(path);
        if (baseUrl == null) {
            return problem(HttpStatus.NOT_FOUND, "No gateway route for " + path);
        }

        String query = request.getQueryString();
        String target = baseUrl + path + (query == null ? "" : "?" + query);
        String requestId = firstNonBlank(
                request.getHeader("X-Correlation-Id"), request.getHeader("X-Request-Id"));
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
        }

        String finalRequestId = requestId;
        try {
            RestClient.RequestBodySpec spec = restClient.method(HttpMethod.valueOf(request.getMethod()))
                    .uri(URI.create(target))
                    .headers(headers -> copyRequestHeaders(request, headers, finalRequestId));
            if (body != null && body.length > 0) {
                spec.body(body);
            }
            return spec.exchange((clientRequest, clientResponse) -> {
                HttpHeaders responseHeaders = new HttpHeaders();
                responseHeaders.putAll(clientResponse.getHeaders());
                responseHeaders.remove(HttpHeaders.TRANSFER_ENCODING);
                responseHeaders.remove(HttpHeaders.CONTENT_LENGTH);
                responseHeaders.remove(HttpHeaders.CONNECTION);
                responseHeaders.set("X-Request-Id", finalRequestId);
                responseHeaders.set("X-Correlation-Id", finalRequestId);
                return new ResponseEntity<>(clientResponse.getBody().readAllBytes(),
                        responseHeaders, clientResponse.getStatusCode());
            });
        } catch (RestClientException ex) {
            log.warn("Gateway route {} failed: {}", target, ex.getMessage());
            return problem(HttpStatus.SERVICE_UNAVAILABLE, "Upstream service unavailable for " + path);
        }
    }

    private String resolve(String path) {
        return routes.entrySet().stream()
                .filter(entry -> path.equals(entry.getKey()) || path.startsWith(entry.getKey() + "/"))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private void copyRequestHeaders(HttpServletRequest request, HttpHeaders headers, String requestId) {
        request.getHeaderNames().asIterator().forEachRemaining(name -> {
            String lower = name.toLowerCase();
            if (lower.equals("host") || lower.equals("content-length") || lower.equals("connection")
                    || lower.equals("transfer-encoding") || lower.equals("x-request-id")
                    || lower.equals("x-correlation-id")) {
                return;
            }
            request.getHeaders(name).asIterator().forEachRemaining(value -> headers.add(name, value));
        });
        headers.set("X-Request-Id", requestId);
        headers.set("X-Correlation-Id", requestId);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private ResponseEntity<byte[]> problem(HttpStatus status, String detail) {
        String json = "{\"type\":\"https://vros.example/errors/gateway\",\"title\":\""
                + status.getReasonPhrase() + "\",\"status\":" + status.value()
                + ",\"detail\":\"" + detail.replace("\"", "'") + "\"}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return new ResponseEntity<>(json.getBytes(StandardCharsets.UTF_8), headers, status);
    }
}
