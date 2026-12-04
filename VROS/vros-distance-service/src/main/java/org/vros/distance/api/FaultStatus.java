package org.vros.distance.api;

import org.vros.distance.FaultMode;

public record FaultStatus(FaultMode mode, long slowDelayMs) {
}
