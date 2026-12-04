package org.vros.platform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.net.URI;

public class SecurityProblemSupport implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public SecurityProblemSupport() {
        this.objectMapper = new ObjectMapper();
    }

    public SecurityProblemSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                authException.getMessage() != null
                        ? authException.getMessage()
                        : "Full authentication is required to access this resource");
        pd.setTitle("Unauthorized");
        pd.setType(URI.create("https://vros.example/errors/unauthorized"));
        pd.setInstance(URI.create(request.getRequestURI()));
        writeResponse(response, HttpStatus.UNAUTHORIZED, pd);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "Access is denied: insufficient role privileges or ownership mismatch");
        pd.setTitle("Forbidden");
        pd.setType(URI.create("https://vros.example/errors/forbidden"));
        pd.setInstance(URI.create(request.getRequestURI()));
        writeResponse(response, HttpStatus.FORBIDDEN, pd);
    }

    private void writeResponse(HttpServletResponse response, HttpStatus status, ProblemDetail pd)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), pd);
    }
}
