package com.longdnh.onward.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;

/**
 * One batch of the outbox, inside one database transaction: lock unpublished rows, publish them, wait for the
 * broker's confirmation, mark them. The rows stay locked while the broker is talked to, so another instance
 * polling at the same moment skips them (SKIP LOCKED) and takes the next ones instead of waiting. If anything
 * fails before the mark, the transaction rolls back, nothing in the table changed, and the next poll sends the
 * batch again: that is the at-least-once guarantee, and why every consumer of these messages is idempotent.
 */
@Slf4j
@Component
public class OutboxRelay {

    private final EntityManager entityManager;
    private final RabbitTemplate rabbitTemplate;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxRelay(EntityManager entityManager, RabbitTemplate rabbitTemplate, OutboxProperties properties,
                       Clock clock) {
        this.entityManager = entityManager;
        this.rabbitTemplate = rabbitTemplate;
        this.properties = properties;
        this.clock = clock;
    }

    /** @return how many rows were published; equal to the batch size means there may be more waiting */
    @Transactional
    @SuppressWarnings("unchecked")
    public int publishBatch() {
        List<Object[]> rows = entityManager.createNativeQuery("""
                        select id, exchange, routing_key, type, payload, created_at
                        from outbox_messages
                        where published_at is null
                        order by created_at, id
                        limit :limit
                        for update skip locked
                        """)
                .setParameter("limit", properties.batchSize())
                .getResultList();
        if (rows.isEmpty()) {
            return 0;
        }

        // Simple publisher confirms: every send in this scope goes over one channel, and waitForConfirms
        // blocks until the broker has written them all to disk (or returns false / throws on timeout).
        Boolean confirmed = rabbitTemplate.invoke(operations -> {
            for (Object[] row : rows) {
                operations.send((String) row[1], (String) row[2], toMessage(row));
            }
            return operations.waitForConfirms(properties.confirmTimeout().toMillis());
        });
        if (!Boolean.TRUE.equals(confirmed)) {
            throw new AmqpException("Broker did not confirm " + rows.size() + " outbox message(s) in time");
        }

        List<UUID> ids = rows.stream().map(row -> (UUID) row[0]).toList();
        entityManager.createNativeQuery(
                        "update outbox_messages set published_at = :now where id in (:ids)")
                .setParameter("now", clock.instant())
                .setParameter("ids", ids)
                .executeUpdate();
        if (log.isDebugEnabled()) {
            Instant now = clock.instant();
            for (Object[] row : rows) {
                log.debug("Outbox message confirmed by broker: messageId={} routingKey={} {} ms after it was written",
                        row[0], row[2], Duration.between((Instant) row[5], now).toMillis());
            }
        }
        return rows.size();
    }

    /** @return how many published rows older than the instant were deleted */
    @Transactional
    public int deletePublishedBefore(Instant threshold) {
        return entityManager.createNativeQuery(
                        "delete from outbox_messages where published_at is not null and published_at < :threshold")
                .setParameter("threshold", threshold)
                .executeUpdate();
    }

    private static Message toMessage(Object[] row) {
        UUID id = (UUID) row[0];
        String type = (String) row[3];
        String payload = (String) row[4];
        Instant createdAt = (Instant) row[5];
        return MessageBuilder
                .withBody(payload.getBytes(StandardCharsets.UTF_8))
                .setContentType("application/json")
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(id.toString())
                .setType(type)
                .setTimestamp(Date.from(createdAt))
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
    }
}
