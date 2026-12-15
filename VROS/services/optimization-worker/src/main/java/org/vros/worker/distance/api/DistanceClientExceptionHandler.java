package org.vros.worker.distance.api;

import org.vros.worker.distance.client.DistanceServiceUnavailableException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
public class DistanceClientExceptionHandler {

    @ExceptionHandler(DistanceServiceUnavailableException.class)
    public ProblemDetail handleUnavailable(DistanceServiceUnavailableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problem.setTitle("Distance service unavailable");
        problem.setType(URI.create("https://vros.example/errors/distance-unavailable"));
        return problem;
    }
}
