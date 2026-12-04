package org.vros.deliveryrequest.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.vros.deliveryrequest.domain.DeliveryRequestConflictException;
import org.vros.deliveryrequest.domain.DeliveryRequestNotFoundException;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
public class DeliveryRequestExceptionHandler {

    @ExceptionHandler(DeliveryRequestNotFoundException.class)
    public ProblemDetail handleNotFound(DeliveryRequestNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Delivery request not found", ex.getMessage(), "not-found");
    }

    @ExceptionHandler(DeliveryRequestConflictException.class)
    public ProblemDetail handleConflict(DeliveryRequestConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Delivery request conflict", ex.getMessage(), "conflict");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return problem(HttpStatus.BAD_REQUEST, "Invalid delivery request", detail, "validation");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ProblemDetail handleMalformedRequest(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, "Malformed request", ex.getMessage(), "validation");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail, String type) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://vros.example/errors/" + type));
        return problem;
    }
}
