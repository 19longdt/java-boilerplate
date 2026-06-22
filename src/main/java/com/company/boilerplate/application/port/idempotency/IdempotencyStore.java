package com.company.boilerplate.application.port.idempotency;

/**
 * Contract for checking and recording processed messages — enables idempotent consumers.
 *
 * <p>Implementations must guarantee atomic check-and-mark semantics to prevent duplicate processing
 * under concurrent message retries (ADR-0301).
 */
public interface IdempotencyStore {

    /**
     * Returns whether a message has already been processed.
     *
     * @param messageId unique message identifier (e.g. {@code comId:productId})
     * @return {@code true} if already processed, {@code false} if not yet seen
     */
    boolean isProcessed(String messageId);

    /**
     * Records the message as processed so that subsequent delivery is skipped.
     *
     * @param messageId unique message identifier
     */
    void markProcessed(String messageId);
}
