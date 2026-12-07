package com.longdnh.onward.tenancy.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.longdnh.onward.common.pagination.PageRequest;
import com.longdnh.onward.common.pagination.PageResult;
import com.longdnh.onward.tenancy.application.dto.MembershipSnapshot;
import com.longdnh.onward.tenancy.domain.Membership;

public interface MembershipRepository {

    /** Inserts a new membership. Must be called inside the caller's transaction. */
    Membership create(Membership membership);

    /**
     * Finds the membership of a user in an organization regardless of status.
     * Callers decide what a REMOVED membership means (deny access, or reactivate on add-member).
     * At most one row exists per (organization, user). Must be called inside the caller's transaction.
     */
    Optional<Membership> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    /**
     * Writes the new state of an existing membership and flushes it immediately, so statements reach
     * the database in call order (ownership transfer relies on this; see the adapter).
     * Must be called inside the caller's transaction.
     */
    Membership update(Membership membership);

    /**
     * All memberships of one organization, any status, ordered by membership id.
     * Always scoped by organization: a membership is never listed outside its tenant.
     * Must be called inside the caller's transaction.
     */
    PageResult<Membership> findByOrganizationId(UUID organizationId, PageRequest page);

    /**
     * Finds a membership by its id, but only inside the given organization. A membership id
     * from organization B used in an organization A route must come back empty.
     * Must be called inside the caller's transaction.
     */
    Optional<Membership> findByOrganizationIdAndId(UUID organizationId, UUID membershipId);

    /** All ACTIVE memberships of one user across organizations. Must be called inside the caller's transaction. */
    List<Membership> findActiveByUserId(UUID userId);

    /**
     * Every membership of every organization, any status, with the member's email, ordered by (updatedAt, id).
     * Not scoped by tenant on purpose: this is the snapshot another service loads to build its copy of all
     * memberships (docs/en/incident-service.md, 4.2), never a client-facing listing.
     * Must be called inside the caller's transaction.
     */
    PageResult<MembershipSnapshot> findAllForSnapshot(PageRequest page);
}
