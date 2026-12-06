package com.longdnh.onward.tenancy.web.dto;

import java.time.Instant;
import java.util.UUID;

import com.longdnh.onward.tenancy.application.dto.MembershipSnapshot;
import com.longdnh.onward.tenancy.domain.Membership;

/**
 * The same fields as the {@code membership.changed} event body minus the message envelope, so a consumer
 * applies a snapshot row and an event with one code path (docs/en/incident-service.md, 4.2).
 */
public record MembershipSnapshotResponse(UUID membershipId, UUID organizationId, UUID userId, String email,
                                         String role, String status, Instant updatedAt) {

    public static MembershipSnapshotResponse from(MembershipSnapshot snapshot) {
        Membership membership = snapshot.membership();
        return new MembershipSnapshotResponse(
                membership.getId(),
                membership.getOrganizationId(),
                membership.getUserId(),
                snapshot.email(),
                membership.getRole().name(),
                membership.getStatus().name(),
                membership.getUpdatedAt());
    }
}
