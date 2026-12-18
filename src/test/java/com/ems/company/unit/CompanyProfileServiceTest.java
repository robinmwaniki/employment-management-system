package com.ems.company.unit;

import com.ems.company.service.CompanyProfileServiceImpl;
import com.ems.dto.request.CompanyProfileRequest;
import com.ems.entity.CompanyProfile;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.CompanyProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyProfileServiceTest {

    @Mock
    private CompanyProfileRepository repository;

    @InjectMocks
    private CompanyProfileServiceImpl service;

    @Test
    void updateProfileNormalizesOptionalCompanyDetails() {
        CompanyProfile profile = new CompanyProfile();
        profile.setId(1);
        when(repository.findById(1)).thenReturn(Optional.of(profile));
        when(repository.saveAndFlush(profile)).thenReturn(profile);

        CompanyProfileRequest request = new CompanyProfileRequest();
        request.setCompanyName("  Data Integrated Limited  ");
        request.setKraPin("  a123456789b ");
        request.setNssfEmployerNumber("  NSSF-123  ");
        request.setShaEmployerNumber("  SHA-456  ");
        request.setAddress("  Nairobi, Kenya  ");
        request.setPhoneNumber("   ");
        request.setEmail("  accounts@example.test  ");

        var response = service.updateProfile(request);

        assertThat(profile.getCompanyName()).isEqualTo("Data Integrated Limited");
        assertThat(profile.getKraPin()).isEqualTo("A123456789B");
        assertThat(profile.getNssfEmployerNumber()).isEqualTo("NSSF-123");
        assertThat(profile.getShaEmployerNumber()).isEqualTo("SHA-456");
        assertThat(profile.getAddress()).isEqualTo("Nairobi, Kenya");
        assertThat(profile.getPhoneNumber()).isNull();
        assertThat(profile.getEmail()).isEqualTo("accounts@example.test");
        assertThat(response.companyName()).isEqualTo("Data Integrated Limited");
        verify(repository).saveAndFlush(profile);
    }

    @Test
    void getProfileFailsClearlyWhenSingletonHasNotBeenInitialized() {
        when(repository.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile())
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Company profile is not initialized");
    }
}
