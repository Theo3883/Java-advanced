package org.vros.worker.distance.client;

/**
 * Raised only when resilience is explicitly disabled: without the patterns the worker cannot
 * degrade gracefully and reports the remote failure to its caller.
 */
public class DistanceServiceUnavailableException extends RuntimeException {

    public DistanceServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
