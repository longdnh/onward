package com.longdnh.onward.outbox;

/**
 * Port for the modules that publish events whose loss would be a bug. The row is inserted in the caller's
 * transaction (the adapter requires one), so the event exists exactly when the change it announces does;
 * delivery to the broker happens later, from {@link OutboxPublisher}, at least once.
 */
public interface OutboxWriter {

    void write(OutboxMessage message);
}
