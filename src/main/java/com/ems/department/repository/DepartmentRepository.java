package com.ems.department.repository;

import com.ems.repository.DepartmentRepository;

/**
 * Department-domain Spring Data repository.
 *
 * The legacy contract is retained as a non-bean base interface until remaining
 * integration tests and consumers complete the package migration.
 */
public interface DepartmentRepository extends com.ems.repository.DepartmentRepository {
}
