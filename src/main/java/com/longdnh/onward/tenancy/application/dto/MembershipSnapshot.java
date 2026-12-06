package com.longdnh.onward.tenancy.application.dto;

import com.longdnh.onward.tenancy.domain.Membership;

/** A membership together with the member's email, as another service's read model wants to see it. */
public record MembershipSnapshot(Membership membership, String email) {
}
