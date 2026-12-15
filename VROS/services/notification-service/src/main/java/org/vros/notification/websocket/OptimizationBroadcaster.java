package org.vros.notification.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class OptimizationBroadcaster {

    public static final String JOB_TOPIC_PREFIX = "/topic/optimization/";
    public static final String GLOBAL_TOPIC = "/topic/optimization";

    private final SimpMessagingTemplate messagingTemplate;

    public void broadcast(OptimizationNotification notification) {
        messagingTemplate.convertAndSend(JOB_TOPIC_PREFIX + notification.jobId(), notification);
        messagingTemplate.convertAndSend(GLOBAL_TOPIC, notification);
        log.debug("Broadcast {} for job {}", notification.status(), notification.jobId());
    }

    public OptimizationNotification progress(java.util.UUID jobId, int progress, String phase, String message, Instant at) {
        return new OptimizationNotification(jobId, "RUNNING", progress, phase, message,
                at == null ? Instant.now() : at);
    }
}
