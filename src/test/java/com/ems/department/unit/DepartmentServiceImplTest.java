package com.ems.department.unit;

import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.dto.response.DepartmentResponse;
import com.ems.department.repository.DepartmentRepository;
import com.ems.department.service.DepartmentServiceImpl;
import com.ems.entity.Department;
import com.ems.exception.DuplicateResourceException;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceImplTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private SystemLogService systemLogService;

    @InjectMocks
    private DepartmentServiceImpl departmentService;

    @Test
    void createDepartment_withUniqueNameAndCode_persistsAndReturnsDepartment() {
        DepartmentRequest request = request();
        when(departmentRepository.existsByName("Engineering")).thenReturn(false);
        when(departmentRepository.existsByCode("ENG")).thenReturn(false);
        when(departmentRepository.save(any(Department.class))).thenAnswer(invocation -> {
            Department department = invocation.getArgument(0);
            department.setId(5L);
            return department;
        });

        DepartmentResponse response = departmentService.createDepartment(request);

        assertEquals(5L, response.getId());
        assertEquals("Engineering", response.getName());
        assertEquals("ENG", response.getCode());
        verify(systemLogService).saveLog(
                "Administrator", "ADMIN", "CREATE DEPARTMENT", "Created department: Engineering");
    }

    @Test
    void createDepartment_withDuplicateName_throwsAndDoesNotSave() {
        when(departmentRepository.existsByName("Engineering")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> departmentService.createDepartment(request()));

        verify(departmentRepository, never()).save(any(Department.class));
    }

    @Test
    void createDepartment_withDuplicateCode_throwsAndDoesNotSave() {
        when(departmentRepository.existsByName("Engineering")).thenReturn(false);
        when(departmentRepository.existsByCode("ENG")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> departmentService.createDepartment(request()));

        verify(departmentRepository, never()).save(any(Department.class));
    }

    @Test
    void getDepartmentById_whenMissing_throwsResourceNotFoundException() {
        when(departmentRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> departmentService.getDepartmentById(404L));
    }

    @Test
    void updateDepartment_whenFound_updatesFieldsAndWritesAuditLog() {
        Department department = Department.builder()
                .id(5L)
                .name("Engineering")
                .code("ENG")
                .build();
        DepartmentRequest request = request();
        request.setName("Platform");
        request.setCode("PLT");
        when(departmentRepository.findById(5L)).thenReturn(Optional.of(department));
        when(departmentRepository.save(department)).thenReturn(department);

        DepartmentResponse response = departmentService.updateDepartment(5L, request);

        assertEquals("Platform", response.getName());
        assertEquals("PLT", response.getCode());
        verify(systemLogService).saveLog(
                "Administrator", "ADMIN", "UPDATE DEPARTMENT", "Updated department: Platform");
    }

    @Test
    void deleteDepartment_whenFound_deletesAndWritesAuditLog() {
        Department department = Department.builder()
                .id(5L)
                .name("Engineering")
                .code("ENG")
                .build();
        when(departmentRepository.findById(5L)).thenReturn(Optional.of(department));

        departmentService.deleteDepartment(5L);

        verify(departmentRepository).delete(department);
        verify(systemLogService).saveLog(
                "Administrator", "ADMIN", "DELETE DEPARTMENT", "Deleted department: Engineering");
    }

    private DepartmentRequest request() {
        DepartmentRequest request = new DepartmentRequest();
        request.setName("Engineering");
        request.setCode("ENG");
        return request;
    }
}
