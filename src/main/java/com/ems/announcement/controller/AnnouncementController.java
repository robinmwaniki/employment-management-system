package com.ems.announcement.controller;

import com.ems.dto.request.AnnouncementRequest;
import com.ems.dto.response.AnnouncementResponse;
import com.ems.exception.ResourceNotFoundException;
import com.ems.announcement.service.AnnouncementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@RestController
@RequestMapping("/api/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    /** All signed-in users may read announcements. */
    @GetMapping
    @PreAuthorize("hasAuthority('announcement.read')")
    public Page<AnnouncementResponse> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return announcementService.getAllAnnouncements(page, size);
    }

    @GetMapping("/public/{publicId}")
    @PreAuthorize("hasAuthority('announcement.read')")
    public AnnouncementResponse getByPublicId(
            Authentication authentication,
            @PathVariable UUID publicId) {
        AnnouncementResponse announcement = announcementService.getAnnouncementByPublicId(publicId);
        boolean employee = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_EMPLOYEE".equals(authority.getAuthority()));
        if (employee) {
            LocalDate today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
            boolean notYetPublished = announcement.getPublishDate() != null
                    && announcement.getPublishDate().isAfter(today);
            boolean expired = announcement.getExpiryDate() != null
                    && announcement.getExpiryDate().isBefore(today);
            if (notYetPublished || expired) {
                throw new ResourceNotFoundException("Announcement not found");
            }
        }
        return announcement;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('announcement.read')")
    public AnnouncementResponse getById(@PathVariable Long id) {

        return announcementService.getAnnouncementById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse create(
            @Valid @RequestBody AnnouncementRequest request) {

        return announcementService.createAnnouncement(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse update(
            @PathVariable Long id,
            @Valid @RequestBody AnnouncementRequest request) {

        return announcementService.updateAnnouncement(id, request);
    }

    @PutMapping("/public/{publicId}")
    @PreAuthorize("hasAuthority('announcement.manage')")
    public AnnouncementResponse updateByPublicId(
            @PathVariable UUID publicId,
            @Valid @RequestBody AnnouncementRequest request) {
        return announcementService.updateAnnouncement(publicId, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('announcement.manage')")
    public void delete(@PathVariable Long id) {

        announcementService.deleteAnnouncement(id);
    }

    @DeleteMapping("/public/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('announcement.manage')")
    public void deleteByPublicId(@PathVariable UUID publicId) {
        announcementService.deleteAnnouncement(publicId);
    }
}
