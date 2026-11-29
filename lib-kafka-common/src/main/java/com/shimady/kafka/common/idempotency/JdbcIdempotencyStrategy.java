package com.shimady.kafka.common.idempotency;

import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.util.Assert;

import javax.sql.DataSource;
import java.util.Map;
import java.util.regex.Pattern;

public final class JdbcIdempotencyStrategy implements IdempotencyStrategy {
    private static final String INSERT = """
            insert into %s.%s
            (listener_name, topic, message_key, processed_at)
            values
            (:listenerName, :topic, :messageKey, current_timestamp)
            on conflict (listener_name, topic, message_key) do nothing
            """;

    private static final String DEFAULT_SCHEMA = "public";
    private static final String DEFAULT_TABLE = "processed_message";

    private static final Pattern IDENTIFIER_PATTERN =
            Pattern.compile("[a-zA-Z_][a-zA-Z0-9_$]{0,62}");

    private final String schemaName;
    private final String tableName;
    private final NamedParameterJdbcTemplate jdbc;

    public JdbcIdempotencyStrategy(@NonNull DataSource dataSource, String schemaName) {
        this(dataSource, schemaName, DEFAULT_TABLE);
    }

    public JdbcIdempotencyStrategy(@NonNull DataSource dataSource) {
        this(dataSource, DEFAULT_SCHEMA, DEFAULT_TABLE);
    }

    public JdbcIdempotencyStrategy(
            @NonNull DataSource dataSource,
            String schemaName,
            String tableName
    ) {
        this.schemaName = validateIdentifier(schemaName, "schemaName");
        this.tableName = validateIdentifier(tableName, "tableName");
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    @Override
    public boolean markProcessed(IdempotencyContext c) {
        int inserted = jdbc.update(
                INSERT.formatted(schemaName, tableName),
                Map.of(
                        "listenerName", c.listenerName(),
                        "topic", c.topic(),
                        "messageKey", c.key()
                )
        );
        return inserted > 0;
    }

    private static String validateIdentifier(String value, String name) {
        Assert.hasText(value, name + " must not be blank");

        if (!IDENTIFIER_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Invalid %s: '%s'. Expected a valid PostgreSQL identifier (max 63 characters)."
                            .formatted(name, value)
            );
        }

        return value;
    }
}