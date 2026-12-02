package com.ashish.ecommerce.user.service;

import com.ashish.ecommerce.common.exception.ApiException;
import com.ashish.ecommerce.user.client.AuthServiceClient;
import com.ashish.ecommerce.user.dto.AuthUserDto;
import com.ashish.ecommerce.user.dto.CreateUserRequest;
import com.ashish.ecommerce.user.dto.UpdateUserRoleRequest;
import com.ashish.ecommerce.user.dto.UserAdminResponse;
import com.ashish.ecommerce.user.entity.UserProfile;
import com.ashish.ecommerce.user.repository.UserProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private AuthServiceClient authServiceClient;

    @InjectMocks
    private AdminUserService adminUserService;

    @Test
    void createUserCreatesAuthUserAndProfileWithSelectedRole() {
        CreateUserRequest request = CreateUserRequest.builder()
                .name("Alice Admin")
                .email("alice@example.com")
                .password("secret123")
                .role("ROLE_ADMIN")
                .build();

        AuthUserDto authUser = AuthUserDto.builder()
                .id(15L)
                .name("Alice Admin")
                .email("alice@example.com")
                .role("ROLE_ADMIN")
                .enabled(true)
                .build();

        when(authServiceClient.createUser(any(CreateUserRequest.class), eq("Bearer token"))).thenReturn(authUser);
        when(userProfileRepository.findByUserId(15L)).thenReturn(Optional.empty());
        when(userProfileRepository.findByEmail("alice@example.com")).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> {
            UserProfile p = inv.getArgument(0);
            p.setId(3L);
            return p;
        });

        UserAdminResponse created = adminUserService.createUser(request, "Bearer token");

        assertEquals(3L, created.getId());
        assertEquals(15L, created.getUserId());
        assertEquals("Alice Admin", created.getName());
        assertEquals("alice@example.com", created.getEmail());
        assertEquals("ROLE_ADMIN", created.getRole());
    }

    @Test
    void getAllUsersSyncsMissingAuthUsersIntoProfiles() {
        AuthUserDto authUser = AuthUserDto.builder()
                .id(20L)
                .name("New User")
                .email("new@example.com")
                .role("ROLE_USER")
                .enabled(true)
                .build();

        UserProfile savedProfile = UserProfile.builder()
                .id(4L)
                .userId(20L)
                .name("New User")
                .email("new@example.com")
                .role("ROLE_USER")
                .build();

        when(authServiceClient.getAllUsers("Bearer token")).thenReturn(List.of(authUser));
        when(userProfileRepository.findByUserId(20L)).thenReturn(Optional.empty());
        when(userProfileRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userProfileRepository.findAll(any(Sort.class))).thenReturn(List.of(savedProfile));

        List<UserAdminResponse> users = adminUserService.getAllUsers("Bearer token");

        verify(userProfileRepository).save(any(UserProfile.class));
        assertEquals(1, users.size());
        assertEquals(20L, users.get(0).getUserId());
        assertEquals("ROLE_USER", users.get(0).getRole());
    }

    @Test
    void createUserRejectsInvalidRoleBeforeCallingAuthService() {
        CreateUserRequest request = CreateUserRequest.builder()
                .name("Bad Role")
                .email("bad@example.com")
                .password("secret123")
                .role("ROLE_UNKNOWN")
                .build();

        ApiException ex = assertThrows(ApiException.class, () -> adminUserService.createUser(request, "Bearer token"));
        assertEquals(400, ex.getStatusCode());
        verify(authServiceClient, never()).createUser(any(), any());
    }

    @Test
    void updateUserRoleSyncsWithAuthServiceAndSavesProfile() {
        UserProfile existing = UserProfile.builder()
                .id(1L)
                .userId(10L)
                .name("User Ten")
                .email("ten@example.com")
                .role("ROLE_USER")
                .build();

        when(userProfileRepository.findByUserId(10L)).thenReturn(Optional.of(existing));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserAdminResponse updated = adminUserService.updateUserRole(
                10L, new UpdateUserRoleRequest("ROLE_ADMIN"), "Bearer token");

        verify(authServiceClient).updateUserRole(10L, "ROLE_ADMIN", "Bearer token");
        assertEquals("ROLE_ADMIN", updated.getRole());
    }
}

