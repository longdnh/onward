package com.longdnh.onward.outbox;

import java.time.Clock;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/**
 * Plain INSERT through the caller's EntityManager, so the outbox row joins whatever transaction the business
 * change is in. MANDATORY propagation turns a call outside a transaction into an error instead of a silently
 * autocommitted row that could outlive a rolled-back change.
 */
@Repository
public class JpaOutboxWriter implements OutboxWriter {

    private final EntityManager entityManager;
    private final Clock clock;

    public JpaOutboxWriter(EntityManager entityManager, Clock clock) {
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void write(OutboxMessage message) {
        entityManager.createNativeQuery("""
                        insert into outbox_messages (id, exchange, routing_key, type, payload, created_at)
                        values (:id, :exchange, :routingKey, :type, cast(:payload as jsonb), :createdAt)
                        """)
                .setParameter("id", message.id())
                .setParameter("exchange", message.exchange())
                .setParameter("routingKey", message.routingKey())
                .setParameter("type", message.type())
                .setParameter("payload", message.payload())
                .setParameter("createdAt", clock.instant())
                .executeUpdate();
    }
}
