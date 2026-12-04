package org.vros.platform.exception;

public class OptimizationJobNotReadyException extends RuntimeException {

    public OptimizationJobNotReadyException(Object jobId, String status) {
        super("Optimization job " + jobId + " is not ready (status " + status + ")");
    }
}
