package com.shimady.kafka.common.idempotency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class JdbcIdempotencyStrategyTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    private JdbcIdempotencyStrategy strategy;
    private NamedParameterJdbcTemplate jdbcTemplate;
    private DataSource dataSource;

    @BeforeEach
    void setUp() {
        dataSource = createDataSource();
        jdbcTemplate = new NamedParameterJdbcTemplate(dataSource);

        jdbcTemplate.getJdbcTemplate().execute("""
                CREATE TABLE IF NOT EXISTS public.processed_message (
                    listener_name VARCHAR(255) NOT NULL,
                    topic VARCHAR(255) NOT NULL,
                    message_key VARCHAR(255) NOT NULL,
                    processed_at TIMESTAMP NOT NULL,
                    CONSTRAINT uk_processed_message
                        UNIQUE (listener_name, topic, message_key)
                )
                """);

        jdbcTemplate.getJdbcTemplate().execute(
                "TRUNCATE TABLE public.processed_message"
        );

        strategy = new JdbcIdempotencyStrategy(dataSource);
    }

    @Test
    void shouldReturnTrueWhenMarkingNewMessage() {
        var context = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        assertTrue(strategy.markProcessed(context));
    }

    @Test
    void shouldReturnFalseWhenMessageHasAlreadyBeenProcessed() {
        var context = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        assertTrue(strategy.markProcessed(context));
        assertFalse(strategy.markProcessed(context));
    }

    @Test
    void shouldNotInsertDuplicateMessages() {
        var context = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        assertTrue(strategy.markProcessed(context));
        assertFalse(strategy.markProcessed(context));
        assertFalse(strategy.markProcessed(context));

        int processedMessages = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM public.processed_message
                        WHERE listener_name = :listenerName
                          AND topic = :topic
                          AND message_key = :messageKey
                        """,
                Map.of(
                        "listenerName", context.listenerName(),
                        "topic", context.topic(),
                        "messageKey", context.key()
                ),
                Integer.class
        );

        assertEquals(1, processedMessages);
    }

    @Test
    void shouldTreatMessagesWithDifferentKeysAsDifferentMessages() {
        var first = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        var second = context(
                "paymentListener",
                "payment-topic",
                "message-456"
        );

        assertTrue(strategy.markProcessed(first));
        assertTrue(strategy.markProcessed(second));

        assertFalse(strategy.markProcessed(first));
        assertFalse(strategy.markProcessed(second));
    }

    @Test
    void shouldTreatMessagesFromDifferentListenersAsDifferentMessages() {
        var first = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        var second = context(
                "refundListener",
                "payment-topic",
                "message-123"
        );

        assertTrue(strategy.markProcessed(first));
        assertTrue(strategy.markProcessed(second));

        assertFalse(strategy.markProcessed(first));
        assertFalse(strategy.markProcessed(second));
    }

    @Test
    void shouldTreatMessagesFromDifferentTopicsAsDifferentMessages() {
        var first = context(
                "paymentListener",
                "payment-topic",
                "message-123"
        );

        var second = context(
                "paymentListener",
                "refund-topic",
                "message-123"
        );

        assertTrue(strategy.markProcessed(first));
        assertTrue(strategy.markProcessed(second));

        assertFalse(strategy.markProcessed(first));
        assertFalse(strategy.markProcessed(second));
    }

    @Test
    void shouldRejectInvalidSchemaName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new JdbcIdempotencyStrategy(
                        dataSource,
                        "invalid-schema"
                )
        );
    }

    @Test
    void shouldRejectInvalidTableName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new JdbcIdempotencyStrategy(
                        dataSource,
                        "public",
                        "invalid-table!"
                )
        );
    }

    @Test
    void shouldRejectBlankSchemaName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new JdbcIdempotencyStrategy(dataSource, "")
        );
    }

    @Test
    void shouldRejectBlankTableName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new JdbcIdempotencyStrategy(
                        dataSource,
                        "public",
                        ""
                )
        );
    }

    @Test
    void shouldRejectNullDataSource() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new JdbcIdempotencyStrategy(null)
        );
    }

    private DataSource createDataSource() {
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(postgres.getJdbcUrl());
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        return dataSource;
    }


    private IdempotencyContext context(
            String listenerName,
            String topic,
            String key
    ) {
        return new IdempotencyContext(listenerName, topic, key);
    }
}