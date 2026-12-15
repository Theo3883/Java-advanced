package org.vros.distance.api;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.vros.distance.domain.DistanceFaultException;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
public class DistanceExceptionHandler {

    @ExceptionHandler(DistanceFaultException.class)
    public ProblemDetail handleFault(DistanceFaultException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
        problem.setTitle("Injected distance-service fault");
        problem.setType(URI.create("https://vros.example/errors/distance-fault"));
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                org.springframework.http.HttpStatus.BAD_REQUEST, detail);
        problem.setTitle("Invalid distance request");
        problem.setType(URI.create("https://vros.example/errors/validation"));
        return problem;
    }
}
