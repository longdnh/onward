package com.longdnh.onward.outbox;

import static com.longdnh.onward.common.Validation.requireNonBlank;
import static com.longdnh.onward.common.Validation.requireUuidV7;

import java.util.UUID;

/**
 * One message waiting in the outbox: where it goes and the JSON body exactly as it will be published. The
 * caller serializes the body itself, so the outbox stays ignorant of every event type and no Java class name
 * ever reaches the broker. {@code id} becomes the AMQP {@code message_id}, and the caller is expected to have
 * put the same value into the body as {@code messageId}.
 */
public record OutboxMessage(UUID id, String exchange, String routingKey, String type, String payload) {

    public OutboxMessage {
        requireUuidV7(id, "id");
        requireNonBlank(exchange, "exchange");
        requireNonBlank(routingKey, "routingKey");
        requireNonBlank(type, "type");
        requireNonBlank(payload, "payload");
    }
}
