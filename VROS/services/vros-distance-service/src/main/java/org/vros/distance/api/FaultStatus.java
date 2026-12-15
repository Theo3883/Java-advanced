package org.vros.distance.api;

import org.vros.distance.domain.FaultMode;

public record FaultStatus(FaultMode mode, long slowDelayMs) {
}
