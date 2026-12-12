package com.ems.repository;

import com.ems.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Temporary compatibility contract for integrations and tests during the
 * department repository package migration. The concrete Spring Data repository
 * lives in the department domain package.
 */
@NoRepositoryBean
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    Optional<Department> findByName(String name);

    Optional<Department> findByPublicId(UUID publicId);

    Optional<Department> findByCode(String code);

    boolean existsByName(String name);

    boolean existsByCode(String code);

    List<Department> findByNameContainingIgnoreCase(String keyword);
}
