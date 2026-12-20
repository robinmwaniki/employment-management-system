package com.ems.announcement.service;

import com.ems.dto.request.AnnouncementRequest;
import com.ems.dto.response.AnnouncementResponse;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.UUID;

public interface AnnouncementService {

    AnnouncementResponse createAnnouncement(AnnouncementRequest request);

    AnnouncementResponse updateAnnouncement(Long id, AnnouncementRequest request);

    AnnouncementResponse updateAnnouncement(UUID publicId, AnnouncementRequest request);

    AnnouncementResponse getAnnouncement(Long id);

    AnnouncementResponse getAnnouncementById(Long id);

    AnnouncementResponse getAnnouncementByPublicId(UUID publicId);

    Page<AnnouncementResponse> getAllAnnouncements(int page, int size);

    void deleteAnnouncement(Long id);

    void deleteAnnouncement(UUID publicId);

    List<AnnouncementResponse> getLatestAnnouncements();
}
