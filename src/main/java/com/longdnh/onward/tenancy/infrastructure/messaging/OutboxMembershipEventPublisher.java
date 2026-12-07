package com.longdnh.onward.tenancy.infrastructure.messaging;

import static com.longdnh.onward.tenancy.infrastructure.messaging.MembershipEventMessages.MEMBERSHIP_CHANGED_KEY;
import static com.longdnh.onward.tenancy.infrastructure.messaging.MembershipEventMessages.MEMBERSHIP_CHANGED_TYPE;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.longdnh.onward.common.id.IdGenerator;
import com.longdnh.onward.outbox.OutboxMessage;
import com.longdnh.onward.outbox.OutboxWriter;
import com.longdnh.onward.tenancy.application.port.MembershipEventPublisher;
import com.longdnh.onward.tenancy.application.port.UserAccountLookup;
import com.longdnh.onward.tenancy.domain.Membership;
import com.longdnh.onward.tenancy.infrastructure.messaging.MembershipEventMessages.MembershipChanged;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns a membership write into a {@code membership.changed} message in the outbox, inside the caller's
 * transaction (OutboxWriter requires one). The outbox publisher relays it to RabbitMQ after commit, at least
 * once; a rolled-back write leaves no message behind.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxMembershipEventPublisher implements MembershipEventPublisher {

    private final OutboxWriter outbox;
    private final UserAccountLookup userAccountLookup;
    private final TenancyMessagingProperties properties;
    private final JsonMapper jsonMapper;
    private final IdGenerator idGenerator;
    private final Clock clock;

    @Override
    public void membershipChanged(Membership membership) {
        // The FK memberships.user_id -> users guarantees the account exists, so empty is a programming error.
        String email = userAccountLookup.emailOf(membership.getUserId())
                .orElseThrow(() -> new IllegalStateException(
                        "No user account for membership " + membership.getId()));

        // One id for both: the outbox row id becomes the AMQP message_id, and consumers deduplicate on either.
        UUID messageId = idGenerator.generate();
        MembershipChanged payload = new MembershipChanged(
                messageId.toString(),
                MEMBERSHIP_CHANGED_TYPE,
                clock.instant(),
                membership.getId(),
                membership.getOrganizationId(),
                membership.getUserId(),
                email,
                membership.getRole().name(),
                membership.getStatus().name(),
                // Postgres keeps microseconds; truncating here makes the event equal to what the snapshot reads back.
                membership.getUpdatedAt().truncatedTo(ChronoUnit.MICROS));

        outbox.write(new OutboxMessage(
                messageId,
                properties.exchange(),
                MEMBERSHIP_CHANGED_KEY,
                MEMBERSHIP_CHANGED_TYPE,
                jsonMapper.writeValueAsString(payload)));
        // Written, not yet committed: if the caller's transaction rolls back, this row never existed.
        log.debug("Outbox row written: messageId={} type={} membership={} {} {} {}", messageId,
                MEMBERSHIP_CHANGED_TYPE, membership.getId(), email, payload.role(), payload.status());
    }
}
