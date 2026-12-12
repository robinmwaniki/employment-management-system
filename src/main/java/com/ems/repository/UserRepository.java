package com.ems.repository;

import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByPublicId(UUID publicId);

    @EntityGraph(attributePaths = {
            "accessRoles",
            "accessRoles.bundles",
            "accessRoles.bundles.permissions"
    })
    Optional<User> findWithAccessControlByUsername(String username);

    @EntityGraph(attributePaths = {
            "accessRoles",
            "accessRoles.bundles",
            "accessRoles.bundles.permissions"
    })
    Optional<User> findWithAccessControlByPublicId(UUID publicId);

    boolean existsByUsername(String username);

    boolean existsByEmployee(Employee employee);

    boolean existsByRole(Role role);
}
