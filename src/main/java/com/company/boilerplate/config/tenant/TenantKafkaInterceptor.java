package com.company.boilerplate.config.tenant;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.kafka.clients.consumer.ConsumerInterceptor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import com.company.boilerplate.infrastructure.tenant.TenantContext;

/**
 * Kafka {@link ConsumerInterceptor} that reads the {@code x-tenant-id} message header and sets
 * {@link TenantContext} before each batch is processed.
 *
 * <p>Registered via {@code spring.kafka.consumer.properties.interceptor.classes} - Kafka
 * instantiates this class directly (not Spring), so it must be stateless.
 *
 * <p>MUST clear {@link TenantContext} in {@link #onCommit} and {@link #close} to prevent
 * ThreadLocal leaks (ADR-0201).
 */
public class TenantKafkaInterceptor implements ConsumerInterceptor<String, Object> {

    private static final Logger LOG = LoggerFactory.getLogger(TenantKafkaInterceptor.class);
    private static final String TENANT_HEADER = "x-tenant-id";
    private static final String DEFAULT_TENANT = "mssql";
    private static final String MDC_KEY = "tenant";

    @Override
    public ConsumerRecords<String, Object> onConsume(ConsumerRecords<String, Object> records) {
        for (ConsumerRecord<String, Object> record : records) {
            Header header = record.headers().lastHeader(TENANT_HEADER);
            String tenant = header != null ? new String(header.value(), StandardCharsets.UTF_8) : DEFAULT_TENANT;
            TenantContext.set(tenant);

            MDC.put(MDC_KEY, tenant);
            LOG.debug("Kafka tenant resolved: {} topic={}", tenant, record.topic());
        }
        return records;
    }

    @Override
    public void onCommit(Map<TopicPartition, OffsetAndMetadata> offsets) {
        TenantContext.clear();
        MDC.remove(MDC_KEY);
    }

    @Override
    public void close() {
        TenantContext.clear();
        MDC.remove(MDC_KEY);
    }

    @Override
    public void configure(Map<String, ?> configs) {
        // no-op: stateless interceptor
    }
}
