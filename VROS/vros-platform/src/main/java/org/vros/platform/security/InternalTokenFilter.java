package org.vros.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Protects {@code /internal/**} endpoints with a shared secret. The gateway never routes
 * {@code /internal/**}, so this is only reachable on the Docker network.
 */
@Component
public class InternalTokenFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Vros-Internal-Token";

    private final String expectedToken;

    public InternalTokenFilter(@Value("${vros.security.internal-token:}") String expectedToken) {
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        if (request.getRequestURI().startsWith("/internal/")
                && StringUtils.hasText(expectedToken)
                && !expectedToken.equals(request.getHeader(HEADER))) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {"type":"https://vros.example/errors/unauthorized","title":"Unauthorized","status":401,
                     "detail":"Missing or invalid internal service token"}""");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
