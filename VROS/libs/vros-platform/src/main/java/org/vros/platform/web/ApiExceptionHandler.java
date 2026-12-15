package org.vros.platform.web;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.vros.platform.exception.ConflictException;
import org.vros.platform.exception.OptimizationJobNotReadyException;
import org.vros.platform.exception.OptimizationSubmissionException;
import org.vros.platform.exception.ResourceNotFoundException;
import org.vros.platform.exception.ServiceUnavailableException;

import java.net.URI;
import java.util.stream.Collectors;

/**
 * Shared RFC 7807 error mapping for every service. Keeping this in one place makes the
 * public error contract consistent after the monolith split.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/not-found"));
        pd.setTitle("Resource Not Found");
        return pd;
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/conflict"));
        pd.setTitle("Conflict");
        return pd;
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ProblemDetail handleUnavailable(ServiceUnavailableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/service-unavailable"));
        pd.setTitle("Dependency Unavailable");
        return pd;
    }

    @ExceptionHandler(OptimizationJobNotReadyException.class)
    public ProblemDetail handleNotReady(OptimizationJobNotReadyException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/job-not-ready"));
        pd.setTitle("Optimization Job Not Ready");
        return pd;
    }

    @ExceptionHandler(OptimizationSubmissionException.class)
    public ProblemDetail handleSubmission(OptimizationSubmissionException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/optimization-unavailable"));
        pd.setTitle("Optimization Unavailable");
        return pd;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, details);
        pd.setType(URI.create("https://vros.example/errors/validation"));
        pd.setTitle("Validation Failed");
        return pd;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraint(ConstraintViolationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/validation"));
        pd.setTitle("Constraint Violation");
        return pd;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setType(URI.create("https://vros.example/errors/validation"));
        pd.setTitle("Invalid Request");
        return pd;
    }
}
