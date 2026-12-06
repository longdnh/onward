package com.longdnh.onward.tenancy.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.longdnh.onward.common.pagination.PageRequest;
import com.longdnh.onward.common.pagination.PageResult;
import com.longdnh.onward.tenancy.application.dto.MembershipSnapshot;
import com.longdnh.onward.tenancy.application.port.MembershipRepository;
import com.longdnh.onward.tenancy.domain.Membership;
import com.longdnh.onward.tenancy.domain.Role;
import com.longdnh.onward.tenancy.infrastructure.persistence.entities.MembershipEntity;

import jakarta.persistence.EntityManager;

@Repository
public class MembershipRepositoryAdapter implements MembershipRepository {

    private final EntityManager entityManager;

    public MembershipRepositoryAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Membership create(Membership membership) {
        MembershipEntity entity = MembershipEntity.fromDomain(membership);
        entityManager.persist(entity);
        return entity.toDomain();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public Optional<Membership> findByOrganizationIdAndUserId(UUID organizationId, UUID userId) {
        // Both ids are always in the predicate: a membership is only ever addressed within its tenant.
        return entityManager.createQuery(
                        "select m from MembershipEntity m where m.organizationId = :organizationId and m.userId = :userId",
                        MembershipEntity.class)
                .setParameter("organizationId", organizationId)
                .setParameter("userId", userId)
                .getResultStream()
                .findFirst()
                .map(MembershipEntity::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Membership update(Membership membership) {
        MembershipEntity merged = entityManager.merge(MembershipEntity.fromDomain(membership));
        // JPA normally defers UPDATEs to commit and may reorder them. The partial unique index
        // on (organization_id) WHERE role = 'OWNER' AND status = 'ACTIVE' is checked per statement,
        // so "old owner -> ADMIN" must hit the database before "new owner -> OWNER". Flushing here
        // makes the statement order equal the call order.
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public PageResult<Membership> findByOrganizationId(UUID organizationId, PageRequest page) {
        List<Membership> items = entityManager.createQuery(
                        "select m from MembershipEntity m where m.organizationId = :organizationId order by m.id",
                        MembershipEntity.class)
                .setParameter("organizationId", organizationId)
                .setFirstResult(page.offset())
                .setMaxResults(page.size())
                .getResultList()
                .stream()
                .map(MembershipEntity::toDomain)
                .toList();

        long total = entityManager.createQuery(
                        "select count(m) from MembershipEntity m where m.organizationId = :organizationId",
                        Long.class)
                .setParameter("organizationId", organizationId)
                .getSingleResult();

        return PageResult.of(items, page, total);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public Optional<Membership> findByOrganizationIdAndId(UUID organizationId, UUID membershipId) {
        return entityManager.createQuery(
                        "select m from MembershipEntity m where m.organizationId = :organizationId and m.id = :id",
                        MembershipEntity.class)
                .setParameter("organizationId", organizationId)
                .setParameter("id", membershipId)
                .getResultStream()
                .findFirst()
                .map(MembershipEntity::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public List<Membership> findActiveByUserId(UUID userId) {
        return entityManager.createQuery(
                        "select m from MembershipEntity m where m.userId = :userId and m.status = :status order by m.organizationId",
                        MembershipEntity.class)
                .setParameter("userId", userId)
                .setParameter("status", Membership.MembershipStatus.ACTIVE)
                .getResultList()
                .stream()
                .map(MembershipEntity::toDomain)
                .toList();
    }

    /**
     * Offset pagination, as decided for v1. Known limit, to be replaced by keyset pagination on (updated_at, id):
     * a membership updated while a caller pages through moves to the end, which can shift an unchanged row
     * into a page already read, so that row is missed until the next resync.
     */
    @Override
    @SuppressWarnings("unchecked")
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public PageResult<MembershipSnapshot> findAllForSnapshot(PageRequest page) {
        // Native SQL: the email lives in identity's users table, which has no JPA entity on this side.
        // Reading it directly is the same single-database concession UserAccountLookupAdapter makes.
        List<Object[]> rows = entityManager.createNativeQuery("""
                        select m.id, m.organization_id, m.user_id, m.role, m.status, m.created_at, m.updated_at, u.email
                        from memberships m
                        join users u on u.id = m.user_id
                        order by m.updated_at, m.id
                        """)
                .setFirstResult(page.offset())
                .setMaxResults(page.size())
                .getResultList();
        List<MembershipSnapshot> items = rows.stream()
                .map(row -> new MembershipSnapshot(
                        new Membership(
                                (UUID) row[0],
                                (UUID) row[1],
                                (UUID) row[2],
                                Role.valueOf((String) row[3]),
                                Membership.MembershipStatus.valueOf((String) row[4]),
                                (Instant) row[5],
                                (Instant) row[6]),
                        (String) row[7]))
                .toList();

        long total = entityManager.createQuery("select count(m) from MembershipEntity m", Long.class)
                .getSingleResult();

        return PageResult.of(items, page, total);
    }
}
