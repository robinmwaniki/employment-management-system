package com.ems.announcement.service;

import com.ems.dto.request.AnnouncementRequest;
import com.ems.dto.response.AnnouncementResponse;
import com.ems.entity.Announcement;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.AnnouncementMapper;
import com.ems.repository.AnnouncementRepository;
import com.ems.announcement.service.AnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AnnouncementServiceImpl implements AnnouncementService {

    private final AnnouncementRepository repository;

    @Override
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse createAnnouncement(AnnouncementRequest request) {
        Announcement announcement = AnnouncementMapper.toEntity(request);
        return AnnouncementMapper.toResponse(repository.save(announcement));
    }

    @Override
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse updateAnnouncement(Long id, AnnouncementRequest request) {
        Announcement announcement = findAnnouncement(id);
        announcement.setTitle(request.getTitle());
        announcement.setMessage(request.getMessage());
        announcement.setPublishDate(request.getPublishDate());
        announcement.setExpiryDate(request.getExpiryDate());
        return AnnouncementMapper.toResponse(repository.save(announcement));
    }

    @Override
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse updateAnnouncement(UUID publicId, AnnouncementRequest request) {
        Announcement announcement = repository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        announcement.setTitle(request.getTitle());
        announcement.setMessage(request.getMessage());
        announcement.setPublishDate(request.getPublishDate());
        announcement.setExpiryDate(request.getExpiryDate());
        return AnnouncementMapper.toResponse(repository.save(announcement));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('announcement.read')")
    public AnnouncementResponse getAnnouncement(Long id) {
        return AnnouncementMapper.toResponse(findAnnouncement(id));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('announcement.read')")
    public AnnouncementResponse getAnnouncementById(Long id) {
        return AnnouncementMapper.toResponse(findAnnouncement(id));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('announcement.read')")
    public AnnouncementResponse getAnnouncementByPublicId(UUID publicId) {
        Announcement announcement = repository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        return AnnouncementMapper.toResponse(announcement);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('announcement.read')")
    public Page<AnnouncementResponse> getAllAnnouncements(int page, int size) {
        return repository.findAll(PageRequest.of(page, size))
                .map(AnnouncementMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('announcement.manage')")
    public void deleteAnnouncement(Long id) {
        Announcement announcement = findAnnouncement(id);
        repository.delete(announcement);
    }

    @Override
    @PreAuthorize("hasAuthority('announcement.manage')")
    public void deleteAnnouncement(UUID publicId) {
        Announcement announcement = repository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        repository.delete(announcement);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('announcement.read')")
    public List<AnnouncementResponse> getLatestAnnouncements() {
        return repository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(AnnouncementMapper::toResponse)
                .toList();
    }

    /** Centralizes not-found handling so all read and write paths behave consistently. */
    private Announcement findAnnouncement(Long id) {
        return repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Announcement not found with id: " + id));
    }
}
