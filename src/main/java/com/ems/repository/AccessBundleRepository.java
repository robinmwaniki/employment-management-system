package com.ems.repository;

import com.ems.entity.AccessBundle;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccessBundleRepository extends JpaRepository<AccessBundle, Long> {

    Optional<AccessBundle> findByCode(String code);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "permissions")
    Optional<AccessBundle> findWithPermissionsById(Long id);
}