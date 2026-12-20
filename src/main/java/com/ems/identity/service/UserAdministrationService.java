package com.ems.identity.service;

import com.ems.dto.request.UserRequest;
import com.ems.dto.response.UserResponse;
import org.springframework.data.domain.Page;
import java.util.UUID;

public interface UserAdministrationService {

    UserResponse createUser(UserRequest request);

    UserResponse updateUser(Long id, UserRequest request);

    UserResponse updateUser(UUID publicId, UserRequest request);

    UserResponse getUser(Long id);

    UserResponse getUserByPublicId(UUID publicId);

    Page<UserResponse> getAllUsers(int page, int size);

    UserResponse enableUser(Long id);

    UserResponse enableUser(UUID publicId);

    UserResponse disableUser(Long id);

    UserResponse disableUser(UUID publicId);

    void deleteUser(Long id);

    void deleteUser(UUID publicId);

}