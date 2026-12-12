package org.vros.optimization.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.vros.contracts.optimization.OptimizationResultEvent;
import org.vros.optimization.api.OptimizationService;

@Slf4j
@Component
@RequiredArgsConstructor
public class OptimizationResultListener {

    private final OptimizationService optimizationService;

    @KafkaListener(
            topics = "${vros.kafka.topics.results}",
            groupId = "${vros.kafka.groups.api}",
            containerFactory = "optimizationListenerContainerFactory")
    public void onResult(ConsumerRecord<String, OptimizationResultEvent> record) {
        KafkaCorrelation.runWithCorrelation(record, () -> {
            if (record.value() == null) {
                log.error("Unreadable optimization result key={} partition={} offset={}",
                        record.key(), record.partition(), record.offset());
                return;
            }
            optimizationService.handleResult(record.value());
        });
    }
}
