package org.vros.distance.domain;

import org.springframework.http.HttpStatus;

/**
 * Injected fault. The status is chosen by the fault mode so a caller can distinguish a
 * server-side error (500) from an unavailable dependency (503).
 */
public class DistanceFaultException extends RuntimeException {

    private final HttpStatus status;

    public DistanceFaultException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
