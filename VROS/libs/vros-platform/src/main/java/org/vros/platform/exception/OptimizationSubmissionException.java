package org.vros.platform.exception;

public class OptimizationSubmissionException extends RuntimeException {

    public OptimizationSubmissionException(String message, Throwable cause) {
        super(message, cause);
    }

    public OptimizationSubmissionException(String message) {
        super(message);
    }
}
