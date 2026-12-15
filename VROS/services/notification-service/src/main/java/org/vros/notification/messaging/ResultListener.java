package org.vros.notification.messaging;

import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.vros.contracts.optimization.OptimizationResultEvent;
import org.vros.notification.websocket.OptimizationBroadcaster;
import org.vros.notification.websocket.OptimizationNotification;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class ResultListener {

    private final OptimizationBroadcaster broadcaster;

    @KafkaListener(
            topics = "${vros.kafka.topics.results}",
            groupId = "${vros.kafka.groups.notifications}",
            containerFactory = "notificationListenerContainerFactory")
    public void onResult(ConsumerRecord<String, OptimizationResultEvent> record) {
        if (record.value() == null) {
            return;
        }
        var event = record.value();
        broadcaster.broadcast(new OptimizationNotification(
                event.jobId(),
                "COMPLETED",
                100,
                "COMPLETED",
                "feasible=" + event.feasible() + ", distanceKm=" + event.totalDistanceKm(),
                event.completedAt() == null ? Instant.now() : event.completedAt()));
    }
}
