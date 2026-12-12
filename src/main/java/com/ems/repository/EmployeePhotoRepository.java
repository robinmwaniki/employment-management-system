package com.ems.repository;

import com.ems.entity.EmployeePhoto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.stream.Stream;

public interface EmployeePhotoRepository extends JpaRepository<EmployeePhoto, Long> {

    /** Streams legacy rows during an explicitly enabled object-storage migration. */
    @Query("select photo from EmployeePhoto photo order by photo.employeeId")
    Stream<EmployeePhoto> streamAll();
}
