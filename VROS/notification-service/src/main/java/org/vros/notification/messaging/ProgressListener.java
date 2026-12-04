package org.vros.notification.messaging;

import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.notification.websocket.OptimizationBroadcaster;

@Component
@RequiredArgsConstructor
public class ProgressListener {

    private final OptimizationBroadcaster broadcaster;

    @KafkaListener(
            topics = "${vros.kafka.topics.progress}",
            groupId = "${vros.kafka.groups.notifications}",
            containerFactory = "notificationListenerContainerFactory")
    public void onProgress(ConsumerRecord<String, OptimizationProgressEvent> record) {
        if (record.value() == null) {
            return;
        }
        var event = record.value();
        broadcaster.broadcast(broadcaster.progress(
                event.jobId(), event.progress(), event.phase(), event.message(), event.at()));
    }
}
