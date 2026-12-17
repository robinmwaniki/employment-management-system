package com.ems.repository;

import com.ems.entity.AccessBundle;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AccessBundleRepository extends JpaRepository<AccessBundle, Long> {

    Optional<AccessBundle> findByCode(String code);

    Optional<AccessBundle> findByPublicId(UUID publicId);

    java.util.List<AccessBundle> findAllByPublicIdIn(java.util.Set<UUID> publicIds);

    @EntityGraph(attributePaths = "permissions")
    Optional<AccessBundle> findWithPermissionsByPublicId(UUID publicId);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "permissions")
    Optional<AccessBundle> findWithPermissionsById(Long id);
}