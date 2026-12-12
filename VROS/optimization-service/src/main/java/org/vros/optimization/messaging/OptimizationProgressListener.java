package org.vros.optimization.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.optimization.api.OptimizationService;

@Slf4j
@Component
@RequiredArgsConstructor
public class OptimizationProgressListener {

    private final OptimizationService optimizationService;

    @KafkaListener(
            topics = "${vros.kafka.topics.progress}",
            groupId = "${vros.kafka.groups.api}",
            containerFactory = "optimizationListenerContainerFactory")
    public void onProgress(ConsumerRecord<String, OptimizationProgressEvent> record) {
        KafkaCorrelation.runWithCorrelation(record, () -> {
            if (record.value() == null) {
                log.warn("Skipping unreadable progress key={} partition={} offset={}",
                        record.key(), record.partition(), record.offset());
                return;
            }
            optimizationService.handleProgress(record.value());
        });
    }
}
