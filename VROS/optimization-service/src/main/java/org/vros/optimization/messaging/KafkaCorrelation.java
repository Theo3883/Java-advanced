package org.vros.optimization.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.vros.observability.CorrelationIdFilter;

import java.nio.charset.StandardCharsets;

/**
 * Restores the correlation id that the worker puts on Kafka response records, so events
 * consumed by the optimization service stay linked to the original HTTP request.
 */
final class KafkaCorrelation {

    private KafkaCorrelation() {
    }

    static void runWithCorrelation(ConsumerRecord<?, ?> record, Runnable action) {
        String correlationId = header(record);
        if (correlationId == null && record.key() != null) {
            correlationId = record.key().toString();
        }

        String previous = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {
            action.run();
        } finally {
            if (previous == null) {
                MDC.remove(CorrelationIdFilter.MDC_KEY);
            } else {
                MDC.put(CorrelationIdFilter.MDC_KEY, previous);
            }
        }
    }

    private static String header(ConsumerRecord<?, ?> record) {
        Header header = record.headers().lastHeader(CorrelationIdFilter.CORRELATION_HEADER);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
