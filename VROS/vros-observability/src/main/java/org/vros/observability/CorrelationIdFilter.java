package org.vros.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Propagates a correlation id from the caller into SLF4J MDC, the request headers and the
 * response.
 *
 * <p>The gateway uses {@code X-Request-Id}; services and the worker also accept
 * {@code X-Correlation-Id}. When the caller did not send one, a UUID is generated. The
 * request is wrapped so downstream components (including Spring Cloud Gateway routes) see
 * both headers, which keeps the id across service hops.</p>
 */
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String MDC_KEY = "correlationId";
    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String REQUEST_HEADER = "X-Request-Id";

    private final String headerName;

    public CorrelationIdFilter(String headerName) {
        this.headerName = headerName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = firstNonBlank(
                request.getHeader(headerName),
                request.getHeader(CORRELATION_HEADER),
                request.getHeader(REQUEST_HEADER));
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
        }

        String previous = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(CORRELATION_HEADER, correlationId);
        response.setHeader(REQUEST_HEADER, correlationId);
        try {
            filterChain.doFilter(
                    new CorrelationRequestWrapper(request, correlationId), response);
        } finally {
            if (previous == null) {
                MDC.remove(MDC_KEY);
            } else {
                MDC.put(MDC_KEY, previous);
            }
        }
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    /**
     * Exposes the resolved correlation id through both header names so that forwarded requests
     * keep the same value even when only one of the headers was supplied by the client.
     */
    private static final class CorrelationRequestWrapper extends HttpServletRequestWrapper {

        private final String correlationId;

        private CorrelationRequestWrapper(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        @Override
        public String getHeader(String name) {
            if (isCorrelationHeader(name)) {
                return correlationId;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (isCorrelationHeader(name)) {
                return Collections.enumeration(Set.of(correlationId));
            }
            return super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.add(CORRELATION_HEADER);
            names.add(REQUEST_HEADER);
            return Collections.enumeration(names);
        }

        private boolean isCorrelationHeader(String name) {
            return name != null
                    && (name.equalsIgnoreCase(CORRELATION_HEADER) || name.equalsIgnoreCase(REQUEST_HEADER));
        }
    }
}
