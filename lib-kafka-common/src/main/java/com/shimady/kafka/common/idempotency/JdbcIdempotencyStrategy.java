package com.shimady.kafka.common.idempotency;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import javax.sql.DataSource;
import java.util.Map;

public final class JdbcIdempotencyStrategy implements IdempotencyStrategy {
    private static final String SELECT = """
            "select count(*)
            from processed_message
            where group_id = :listenerName
            and topic = :topic
            and message_key= :messageKey"
            """;
    private static final String UPDATE = """
            "insert into processed_message
            (group_id, topic, message_key, processed_at)
            values
            (:listenerName, :topic, :messageKey, current_timestamp)
            on conflict do nothing"
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcIdempotencyStrategy(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    @Override
    public boolean isProcessed(IdempotencyContext c) {
        Integer count = jdbc.queryForObject(
                SELECT,
                Map.of("listenerName", c.listenerName(), "topic", c.topic(), "messageKey", c.key()),
                Integer.class
        );
        return count != null && count > 0;
    }

    @Override
    public void markProcessed(IdempotencyContext c) {
        jdbc.update(
                UPDATE,
                Map.of("listenerName", c.listenerName(), "topic", c.topic(), "messageKey", c.key())
        );
    }
}
