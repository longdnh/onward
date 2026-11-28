package com.longdnh.onward.outbox;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.amqp.AmqpException;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * The poller. Each tick drains the outbox in batches through {@link OutboxRelay}; the batch method is on
 * another bean so that its {@code @Transactional} proxy applies. A broker or database outage is logged once
 * when it starts and once when it ends rather than on every tick, and otherwise simply leaves the rows where
 * they are: the next tick retries, which is the whole point of the outbox.
 */
@Slf4j
@Component
public class OutboxPublisher {

    /** Upper bound on batches per tick so a flood cannot keep one tick running forever. */
    private static final int MAX_BATCHES_PER_TICK = 10;

    private final OutboxRelay relay;
    private final OutboxProperties properties;
    private final Clock clock;
    private final AtomicBoolean paused = new AtomicBoolean(false);

    public OutboxPublisher(OutboxRelay relay, OutboxProperties properties, Clock clock) {
        this.relay = relay;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval:PT0.5S}")
    public void relay() {
        try {
            int published = 0;
            for (int batch = 0; batch < MAX_BATCHES_PER_TICK; batch++) {
                int count = relay.publishBatch();
                published += count;
                if (count < properties.batchSize()) {
                    break;
                }
            }
            if (paused.compareAndSet(true, false)) {
                log.info("Outbox publishing resumed; {} message(s) published", published);
            } else if (published > 0) {
                log.debug("Outbox published {} message(s)", published);
            }
        } catch (AmqpException | DataAccessException exception) {
            if (paused.compareAndSet(false, true)) {
                log.warn("Outbox publishing paused until the broker and database are reachable again: {}",
                        exception.getClass().getName());
            } else {
                log.debug("Outbox still paused: {}", exception.getClass().getName());
            }
        }
    }

    @Scheduled(cron = "${app.outbox.cleanup-cron:0 0 3 * * *}")
    public void cleanup() {
        try {
            int deleted = relay.deletePublishedBefore(clock.instant().minus(properties.retention()));
            if (deleted > 0) {
                log.info("Outbox cleanup deleted {} published message(s) older than {}", deleted,
                        properties.retention());
            }
        } catch (DataAccessException exception) {
            log.warn("Outbox cleanup skipped: {}", exception.getClass().getName());
        }
    }
}
