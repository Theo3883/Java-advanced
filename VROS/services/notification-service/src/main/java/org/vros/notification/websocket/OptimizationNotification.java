package org.vros.notification.websocket;

import java.time.Instant;
import java.util.UUID;

public record OptimizationNotification(
        UUID jobId,
        String status,
        int progress,
        String phase,
        String message,
        Instant at) {
}
