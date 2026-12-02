package com.ashish.ecommerce.user.service;

import com.ashish.ecommerce.common.exception.ApiException;
import com.ashish.ecommerce.user.client.AuthServiceClient;
import com.ashish.ecommerce.user.dto.AuthUserDto;
import com.ashish.ecommerce.user.dto.CreateUserRequest;
import com.ashish.ecommerce.user.dto.UpdateUserRoleRequest;
import com.ashish.ecommerce.user.dto.UserAdminResponse;
import com.ashish.ecommerce.user.entity.UserProfile;
import com.ashish.ecommerce.user.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AdminUserService {

    private final UserProfileRepository userProfileRepository;
    private final AuthServiceClient authServiceClient;

    public AdminUserService(UserProfileRepository userProfileRepository, AuthServiceClient authServiceClient) {
        this.userProfileRepository = userProfileRepository;
        this.authServiceClient = authServiceClient;
    }

    @Transactional
    public List<UserAdminResponse> getAllUsers(String authorizationHeader) {
        syncUsersFromAuthService(authorizationHeader);
        return userProfileRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::mapToAdminResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserAdminResponse createUser(CreateUserRequest request, String authorizationHeader) {
        String normalizedRole = normalizeRole(request.getRole());
        CreateUserRequest authRequest = CreateUserRequest.builder()
                .name(request.getName().trim())
                .email(request.getEmail().trim())
                .password(request.getPassword())
                .role(normalizedRole)
                .build();

        AuthUserDto createdAuth = authServiceClient.createUser(authRequest, authorizationHeader);

        try {
            UserProfile profile = userProfileRepository.findByUserId(createdAuth.getId())
                    .or(() -> userProfileRepository.findByEmail(createdAuth.getEmail()))
                    .orElseGet(UserProfile::new);

            profile.setUserId(createdAuth.getId());
            profile.setEmail(createdAuth.getEmail());
            profile.setName(createdAuth.getName());
            profile.setRole(normalizeRole(createdAuth.getRole()));

            UserProfile saved = userProfileRepository.save(profile);
            return mapToAdminResponse(saved);
        } catch (RuntimeException ex) {
            try {
                authServiceClient.deleteUser(createdAuth.getId(), authorizationHeader);
            } catch (Exception rollbackEx) {
                log.error("Failed to rollback auth user {} after profile creation error: {}",
                        createdAuth.getId(), rollbackEx.getMessage());
            }
            throw ex;
        }
    }

    @Transactional
    public UserAdminResponse updateUserRole(Long userId, UpdateUserRoleRequest request, String authorizationHeader) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ApiException("User profile not found for ID: " + userId, 404));

        String normalizedRole = normalizeRole(request.getRole());
        authServiceClient.updateUserRole(profile.getUserId(), normalizedRole, authorizationHeader);

        profile.setRole(normalizedRole);
        UserProfile saved = userProfileRepository.save(profile);
        return mapToAdminResponse(saved);
    }

    @Transactional
    public void deleteUser(Long userId, String authorizationHeader) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ApiException("User profile not found for ID: " + userId, 404));

        authServiceClient.deleteUser(profile.getUserId(), authorizationHeader);
        userProfileRepository.delete(profile);
    }

    private void syncUsersFromAuthService(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return;
        }
        try {
            List<AuthUserDto> authUsers = authServiceClient.getAllUsers(authorizationHeader);
            for (AuthUserDto authUser : authUsers) {
                if (authUser.getId() == null || authUser.getEmail() == null) {
                    continue;
                }
                Optional<UserProfile> existingByUserId = userProfileRepository.findByUserId(authUser.getId());
                if (existingByUserId.isPresent()) {
                    UserProfile profile = existingByUserId.get();
                    if ("User".equals(profile.getName()) && authUser.getName() != null && !authUser.getName().isBlank()) {
                        profile.setName(authUser.getName());
                        userProfileRepository.save(profile);
                    }
                    continue;
                }

                if (userProfileRepository.findByEmail(authUser.getEmail()).isPresent()) {
                    continue;
                }

                UserProfile profile = UserProfile.builder()
                        .userId(authUser.getId())
                        .email(authUser.getEmail())
                        .name(authUser.getName() != null && !authUser.getName().isBlank() ? authUser.getName() : "User")
                        .role(normalizeRole(authUser.getRole()))
                        .build();
                userProfileRepository.save(profile);
            }
        } catch (Exception ex) {
            log.warn("Could not sync users from auth-service: {}", ex.getMessage());
        }
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_USER";
        }
        String normalized = role.trim().toUpperCase();
        if (!normalized.startsWith("ROLE_")) {
            normalized = "ROLE_" + normalized;
        }
        if (!"ROLE_USER".equals(normalized) && !"ROLE_ADMIN".equals(normalized)) {
            throw new ApiException("Invalid role: " + role + ". Allowed roles are ROLE_USER and ROLE_ADMIN", 400);
        }
        return normalized;
    }

    private UserAdminResponse mapToAdminResponse(UserProfile profile) {
        return UserAdminResponse.builder()
                .id(profile.getId())
                .userId(profile.getUserId())
                .email(profile.getEmail())
                .name(profile.getName())
                .phone(profile.getPhone())
                .avatarUrl(profile.getAvatarUrl())
                .role(profile.getRole())
                .createdAt(profile.getCreatedAt())
                .build();
    }
}
