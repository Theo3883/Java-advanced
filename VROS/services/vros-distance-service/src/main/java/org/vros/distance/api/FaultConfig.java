package org.vros.distance.api;

import org.vros.distance.domain.FaultMode;

/**
 * Runtime fault configuration. {@code slowDelayMs} is optional; when omitted the configured
 * default is kept.
 */
public record FaultConfig(FaultMode mode, Long slowDelayMs) {
}
