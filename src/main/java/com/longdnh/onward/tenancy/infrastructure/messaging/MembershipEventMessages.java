package com.longdnh.onward.tenancy.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Wire format of the membership events, as other services read them (docs/en/incident-service.md, 4.1).
 * Language-neutral by design: plain JSON, no Java class names, versioned type names, ISO-8601 instants, enums
 * as their names. Changing a field here changes the contract; add a new type version instead of altering one.
 */
final class MembershipEventMessages {

    static final String MEMBERSHIP_CHANGED_TYPE = "onward.account.membership-changed.v1";

    static final String MEMBERSHIP_CHANGED_KEY = "membership.changed";

    private MembershipEventMessages() {
    }

    /**
     * The full state of one membership after a write (event-carried state transfer): a consumer upserts it,
     * ignoring an event whose {@code updatedAt} is older than what it already holds.
     */
    record MembershipChanged(String messageId, String type, Instant occurredAt,
                             UUID membershipId, UUID organizationId, UUID userId, String email,
                             String role, String status, Instant updatedAt) {
    }
}
