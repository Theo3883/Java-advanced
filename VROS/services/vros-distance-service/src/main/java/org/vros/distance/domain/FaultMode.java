package org.vros.distance.domain;

/**
 * Fault modes exposed by the service so the worker can be exercised deterministically.
 */
public enum FaultMode {
    /** Normal operation. */
    NONE,
    /** Sleep before answering to simulate a slow upstream. */
    SLOW,
    /** Answer with HTTP 500 to simulate an application failure. */
    ERROR,
    /** Answer with HTTP 503 to simulate an unavailable upstream. */
    UNAVAILABLE
}
