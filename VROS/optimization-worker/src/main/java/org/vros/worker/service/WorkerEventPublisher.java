package org.vros.worker.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.vros.contracts.optimization.AckStatus;
import org.vros.contracts.optimization.OptimizationAckEvent;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.contracts.optimization.OptimizationRequestEvent;
import org.vros.contracts.optimization.OptimizationResultEvent;
import org.vros.observability.CorrelationIdFilter;
import org.vros.worker.config.WorkerKafkaProperties;
import org.vros.worker.metrics.WorkerMetrics;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Publishes worker events to Kafka. All events are keyed by {@code jobId} so per-job ordering is
 * preserved inside each topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkerEventPublisher {

    private static final String DLT_EXCEPTION_MESSAGE = "kafka_dlt-exception-message";
    private static final String DLT_EXCEPTION_FQCN = "kafka_dlt-exception-fqcn";
    private static final String DLT_ORIGINAL_TOPIC = "kafka_dlt-original-topic";

    private final KafkaTemplate<String, Object> optimizationKafkaTemplate;
    private final WorkerKafkaProperties properties;
    private final WorkerMetrics metrics;

    /**
     * In the eos profile the result and its terminal ack are written in one Kafka transaction, so
     * VROS never observes a COMPLETED ack without a result (or vice versa).
     */
    @org.springframework.beans.factory.annotation.Value("${vros.worker.eos:false}")
    private boolean eos;

    public void publishAck(UUID jobId, AckStatus status, String message) {
        OptimizationAckEvent event = new OptimizationAckEvent(
                OptimizationRequestEvent.CURRENT_SCHEMA_VERSION, jobId, status, message, Instant.now());
        send(properties.getTopics().getAcks(), jobId, event);
    }

    public void publishProgress(UUID jobId, int progress, String phase, String message) {
        OptimizationProgressEvent event = new OptimizationProgressEvent(
                OptimizationRequestEvent.CURRENT_SCHEMA_VERSION, jobId, progress, phase, message, Instant.now());
        send(properties.getTopics().getProgress(), jobId, event);
        metrics.progressPublished();
    }

    public void publishResult(OptimizationResultEvent event) {
        send(properties.getTopics().getResults(), event.jobId(), event);
    }

    /**
     * Publishes the result and the COMPLETED ack. Without EOS they are two idempotent sends;
     * with EOS they share a Kafka transaction.
     */
    public void publishCompletion(OptimizationResultEvent result) {
        OptimizationAckEvent ack = new OptimizationAckEvent(
                OptimizationRequestEvent.CURRENT_SCHEMA_VERSION,
                result.jobId(),
                AckStatus.COMPLETED,
                "Optimization completed",
                Instant.now());
        if (!eos) {
            publishResult(result);
            publishAck(result.jobId(), AckStatus.COMPLETED, "Optimization completed");
            return;
        }
        optimizationKafkaTemplate.executeInTransaction(operations -> {
            operations.send(record(properties.getTopics().getResults(), result.jobId(), result));
            operations.send(record(properties.getTopics().getAcks(), result.jobId(), ack));
            return true;
        });
    }

    public void publishToDlt(OptimizationRequestEvent request, Throwable error) {
        ProducerRecord<String, Object> record = record(
                properties.getTopics().getRequestsDlt(), request.jobId(), request);
        record.headers()
                .add(new RecordHeader(DLT_EXCEPTION_MESSAGE,
                        bytes(error.getMessage() == null ? error.getClass().getName() : error.getMessage())))
                .add(new RecordHeader(DLT_EXCEPTION_FQCN, bytes(error.getClass().getName())))
                .add(new RecordHeader(DLT_ORIGINAL_TOPIC,
                        bytes(properties.getTopics().getRequests())));
        optimizationKafkaTemplate.send(record).whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Could not publish job {} to the dead-letter topic", request.jobId(), throwable);
            }
        });
        metrics.jobDeadLettered();
    }

    private void send(String topic, UUID jobId, Object event) {
        optimizationKafkaTemplate.send(record(topic, jobId, event))
                .whenComplete((result, throwable) -> {
                    if (throwable != null) {
                        log.error("Could not publish {} to {}", event.getClass().getSimpleName(), topic, throwable);
                    }
                });
    }

    /**
     * Carries the HTTP request correlation id through the worker's Kafka responses. This keeps
     * one id across gateway -> optimization-service -> Kafka -> worker -> Kafka -> service logs.
     */
    private ProducerRecord<String, Object> record(String topic, UUID jobId, Object event) {
        ProducerRecord<String, Object> record =
                new ProducerRecord<>(topic, jobId.toString(), event);
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = jobId.toString();
        }
        record.headers().add(new RecordHeader(
                CorrelationIdFilter.CORRELATION_HEADER, bytes(correlationId)));
        return record;
    }

    private byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
