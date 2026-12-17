package com.ems.repository;

import com.ems.entity.AccessRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AccessRoleRepository extends JpaRepository<AccessRole, Long> {

    Optional<AccessRole> findByCode(String code);

    Optional<AccessRole> findByPublicId(UUID publicId);

    java.util.List<AccessRole> findAllByPublicIdIn(java.util.Set<UUID> publicIds);

    @EntityGraph(attributePaths = {"bundles", "bundles.permissions"})
    Optional<AccessRole> findWithBundlesByPublicId(UUID publicId);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"bundles", "bundles.permissions"})
    Optional<AccessRole> findWithBundlesById(Long id);

    @Query("select case when count(r) > 0 then true else false end from AccessRole r join r.bundles b where b.id = :bundleId")
    boolean isBundleAssignedToRole(@Param("bundleId") Long bundleId);
}