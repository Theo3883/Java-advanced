package org.vros.optimization.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.vros.optimization.api.OptimizationService;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OptimizationResultDlqListener {

    private static final String[] REASON_HEADERS = {
            "kafka_exception-message", "kafka_dlt-exception-message",
            "kafka_exception-fqcn", "kafka_dlt-exception-fqcn"};

    private final OptimizationService optimizationService;

    @KafkaListener(
            topics = "${vros.kafka.topics.results-dlt}",
            groupId = "${vros.kafka.groups.api-dlq}",
            containerFactory = "resultsDltListenerContainerFactory")
    public void onDeadLetter(ConsumerRecord<String, byte[]> record) {
        KafkaCorrelation.runWithCorrelation(record, () -> {
            UUID jobId = parseUuid(record.key());
            String reason = firstHeader(record);
            log.error("Dead-lettered result key={} jobId={} reason={}", record.key(), jobId, reason);
            if (jobId != null) {
                optimizationService.markDeadLettered(jobId,
                        "Result dead-lettered after retries: " + (reason == null ? "unknown error" : reason));
            }
        });
    }

    private String firstHeader(ConsumerRecord<?, ?> record) {
        for (String name : REASON_HEADERS) {
            var header = record.headers().lastHeader(name);
            if (header != null && header.value() != null) {
                return new String(header.value(), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private UUID parseUuid(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
