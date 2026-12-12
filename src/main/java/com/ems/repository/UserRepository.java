package com.ems.repository;

import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query("select case when count(u) > 0 then true else false end from User u join u.accessRoles r where r.id = :accessRoleId")
    boolean isAccessRoleAssignedToUser(@Param("accessRoleId") Long accessRoleId);
}
