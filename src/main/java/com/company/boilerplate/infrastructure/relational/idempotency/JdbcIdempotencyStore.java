package com.company.boilerplate.infrastructure.relational.idempotency;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.company.boilerplate.application.port.idempotency.IdempotencyStore;

/**
 * JDBC-backed {@link IdempotencyStore} that persists processed message ids in the {@code
 * processed_message} table.
 *
 * <p>The {@code processed_message.message_id} column has a PRIMARY KEY constraint — duplicate
 * inserts are rejected by the database, preventing double-processing even under concurrent retries.
 */
@Component
public class JdbcIdempotencyStore implements IdempotencyStore {

    private static final int NONE = 0;

    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates the store with a JDBC template.
     *
     * @param jdbcTemplate Spring JDBC template backed by the primary datasource
     */
    public JdbcIdempotencyStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isProcessed(String messageId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM processed_message WHERE message_id = ?", Integer.class, messageId);
        return count != null && count > NONE;
    }

    @Override
    public void markProcessed(String messageId) {
        jdbcTemplate.update(
                "INSERT INTO processed_message (message_id, processed_at)" + " VALUES (?, CURRENT_TIMESTAMP)",
                messageId);
    }
}
