package com.ems.announcement.unit;

import com.ems.announcement.service.AnnouncementServiceImpl;
import com.ems.dto.request.AnnouncementRequest;
import com.ems.entity.Announcement;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.AnnouncementRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnnouncementServicePublicIdTest {
    @Mock
    private AnnouncementRepository repository;

    @InjectMocks
    private AnnouncementServiceImpl service;

    @Test
    void updatesAnnouncementUsingPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Announcement announcement = Announcement.builder()
                .id(12L)
                .title("Old title")
                .message("Old message")
                .build();
        AnnouncementRequest request = new AnnouncementRequest();
        request.setTitle("Updated title");
        request.setMessage("Updated message");
        request.setPublishDate(LocalDate.of(2026, 12, 17));
        request.setExpiryDate(LocalDate.of(2027, 1, 17));
        when(repository.findByPublicId(publicId)).thenReturn(Optional.of(announcement));
        when(repository.save(announcement)).thenReturn(announcement);

        var response = service.updateAnnouncement(publicId, request);

        assertThat(response.getId()).isEqualTo(12L);
        assertThat(response.getTitle()).isEqualTo("Updated title");
        assertThat(response.getMessage()).isEqualTo("Updated message");
        assertThat(response.getPublishDate()).isEqualTo(request.getPublishDate());
        assertThat(response.getExpiryDate()).isEqualTo(request.getExpiryDate());
        verify(repository).findByPublicId(publicId);
        verify(repository).save(announcement);
    }

    @Test
    void deletesAnnouncementUsingPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Announcement announcement = Announcement.builder().id(13L).title("Remove me").build();
        when(repository.findByPublicId(publicId)).thenReturn(Optional.of(announcement));

        service.deleteAnnouncement(publicId);

        verify(repository).findByPublicId(publicId);
        verify(repository).delete(announcement);
    }

    @Test
    void missingAnnouncementPublicUuidReturnsNotFound() {
        UUID publicId = UUID.randomUUID();
        when(repository.findByPublicId(publicId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateAnnouncement(publicId, new AnnouncementRequest()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
