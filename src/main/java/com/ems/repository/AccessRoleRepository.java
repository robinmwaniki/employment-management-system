package com.ems.repository;

import com.ems.entity.AccessRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccessRoleRepository extends JpaRepository<AccessRole, Long> {

    Optional<AccessRole> findByCode(String code);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"bundles", "bundles.permissions"})
    Optional<AccessRole> findWithBundlesById(Long id);
}