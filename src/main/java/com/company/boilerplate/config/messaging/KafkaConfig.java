package com.company.boilerplate.config.messaging;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka consumer error-handling configuration.
 *
 * <p>Registers a {@link DefaultErrorHandler} that retries failed messages up to 3 times with a 500
 * ms fixed delay, then routes them to {@code <original-topic>.DLT} via {@link
 * DeadLetterPublishingRecoverer} (see plan STEP-05).
 *
 * <p>Spring Boot's {@code KafkaAutoConfiguration} picks up the single {@link DefaultErrorHandler}
 * bean via {@code ConcurrentKafkaListenerContainerFactoryConfigurer} and wires it automatically.
 */
@Configuration
public class KafkaConfig {

    private static final long RETRY_INTERVAL_MS = 500L;
    private static final long MAX_RETRY_ATTEMPTS = 3L;

    /**
     * Creates the Kafka error handler with dead-letter recovery and fixed-backoff retry.
     *
     * @param kafkaTemplate used to forward failed messages to the {@code .DLT} topic
     * @return configured error handler picked up by Spring Boot auto-configuration
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<?, ?> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        return new DefaultErrorHandler(recoverer, new FixedBackOff(RETRY_INTERVAL_MS, MAX_RETRY_ATTEMPTS));
    }
}
