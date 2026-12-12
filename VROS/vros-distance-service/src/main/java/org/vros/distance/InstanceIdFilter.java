package org.vros.distance;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Adds the serving instance to every response. The advanced load-balancing demo calls the
 * gateway repeatedly and compares {@code X-Instance-Id} values to prove that requests are
 * distributed across replicas.
 */
@Component
public class InstanceIdFilter extends OncePerRequestFilter {

    private final String instanceId;

    public InstanceIdFilter(
            @Value("${spring.application.name:vros-distance-service}") String applicationName,
            @Value("${server.port:8083}") String port,
            @Value("${HOSTNAME:local}") String hostname) {
        this.instanceId = applicationName + "-" + hostname + "-" + port;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader("X-Instance-Id", instanceId);
        filterChain.doFilter(request, response);
    }
}
