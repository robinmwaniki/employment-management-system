package com.ems.repository;

import com.ems.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnnouncementRepository
        extends JpaRepository<Announcement, Long> {

    Optional<Announcement> findByPublicId(UUID publicId);

    List<Announcement> findAllByOrderByCreatedAtDesc();

}