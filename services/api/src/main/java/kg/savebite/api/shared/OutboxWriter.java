package kg.savebite.api.shared;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox: событие пишется в той же транзакции, что и бизнес-изменение.
 * Отправка (push, аналитика) — отдельным процессом, пока не реализована.
 */
@Component
public class OutboxWriter {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public OutboxWriter(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(String aggregateType, UUID aggregateId, String eventType, String jsonPayload) {
        jdbc.update("""
                INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload, created_at)
                VALUES (?, ?, ?, ?, ?::jsonb, ?)
                """, UUID.randomUUID(), aggregateType, aggregateId, eventType, jsonPayload,
                Timestamp.from(clock.instant()));
    }
}
