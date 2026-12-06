package com.longdnh.onward.tenancy.web;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.longdnh.onward.common.constants.ApiPaths;
import com.longdnh.onward.common.pagination.PageRequest;
import com.longdnh.onward.tenancy.application.service.MembershipService;
import com.longdnh.onward.tenancy.web.dto.MembershipSnapshotResponse;
import com.longdnh.onward.tenancy.web.dto.PageResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/**
 * Membership snapshot for another service's read model; reachable only with the internal token (see
 * InternalSecurityConfiguration) and not routed by the gateway. Pages are ordered by (updatedAt, id), so a
 * consumer that loads them while events keep arriving ends up consistent: its upsert keeps whichever copy
 * has the later updatedAt.
 */
@RestController
@RequestMapping(path = ApiPaths.Internal.MEMBERSHIPS, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class InternalMembershipController {

    private final MembershipService membershipService;

    @GetMapping
    public ResponseEntity<PageResponse<MembershipSnapshotResponse>> snapshot(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "" + PageRequest.MAX_SIZE) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(PageResponse.from(
                        membershipService.snapshot(new PageRequest(page, size)),
                        MembershipSnapshotResponse::from));
    }
}
