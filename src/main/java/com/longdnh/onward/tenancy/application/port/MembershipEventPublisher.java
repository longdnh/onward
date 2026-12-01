package com.longdnh.onward.tenancy.application.port;

import com.longdnh.onward.tenancy.domain.Membership;

/**
 * Announces the new state of a membership to whoever keeps a copy of it outside this process (the Incident
 * service's read model, docs/en/incident-service.md, 4.1). Every path that writes a membership calls this inside
 * the same transaction, so the change and its announcement commit or roll back together.
 */
public interface MembershipEventPublisher {

    /** Must be called inside the transaction that wrote {@code membership}, with the state as written. */
    void membershipChanged(Membership membership);
}
