package com.ems.repository;

import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByPublicId(UUID publicId);

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmployee(Employee employee);

    boolean existsByRole(Role role);

}
