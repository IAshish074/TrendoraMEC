package com.ashish.ecommerce.auth.service;

import com.ashish.ecommerce.auth.dto.AdminCreateUserRequest;
import com.ashish.ecommerce.auth.dto.AuthUserResponse;
import com.ashish.ecommerce.auth.dto.RegisterRequest;
import com.ashish.ecommerce.auth.entity.Role;
import com.ashish.ecommerce.auth.entity.User;
import com.ashish.ecommerce.auth.messaging.AuthEventPublisher;
import com.ashish.ecommerce.auth.repository.PasswordResetTokenRepository;
import com.ashish.ecommerce.auth.repository.RoleRepository;
import com.ashish.ecommerce.auth.repository.UserRepository;
import com.ashish.ecommerce.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceAdminTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private AuthEventPublisher eventPublisher;

    @InjectMocks
    private AuthService authService;

    @Test
    void createUserByAdminAssignsRequestedAdminRole() {
        AdminCreateUserRequest request = AdminCreateUserRequest.builder()
                .name("Alice Admin")
                .email("alice@example.com")
                .password("secret123")
                .role("ROLE_ADMIN")
                .build();

        Role adminRole = Role.builder().id(2L).name("ROLE_ADMIN").build();
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(roleRepository.findByName("ROLE_ADMIN")).thenReturn(Optional.of(adminRole));
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        AuthUserResponse response = authService.createUserByAdmin(request);

        assertEquals(42L, response.getId());
        assertEquals("Alice Admin", response.getName());
        assertEquals("alice@example.com", response.getEmail());
        assertEquals("ROLE_ADMIN", response.getRole());
        verify(eventPublisher).publishUserRegistered(42L, "alice@example.com", "Alice Admin");
    }

    @Test
    void createUserByAdminRejectsInvalidRole() {
        AdminCreateUserRequest request = AdminCreateUserRequest.builder()
                .name("Bob")
                .email("bob@example.com")
                .password("secret123")
                .role("SUPER_OWNER")
                .build();

        when(userRepository.existsByEmail("bob@example.com")).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class, () -> authService.createUserByAdmin(request));
        assertEquals(400, ex.getStatusCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void publicRegisterAlwaysAssignsRoleUserEvenIfRolePassed() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Carol");
        request.setEmail("carol@example.com");
        request.setPassword("secret123");
        request.setRole("ROLE_ADMIN");

        Role userRole = Role.builder().id(1L).name("ROLE_USER").build();
        when(userRepository.existsByEmail("carol@example.com")).thenReturn(false);
        when(roleRepository.findByName("ROLE_USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(7L);
            return u;
        });
        when(jwtService.generateAccessToken(any(), any(), any())).thenReturn("jwt");
        when(refreshTokenService.createRefreshToken(any()))
                .thenReturn(com.ashish.ecommerce.auth.entity.RefreshToken.builder().token("ref").build());

        var response = authService.register(request);

        assertEquals("ROLE_USER", response.getRole());
    }

    @Test
    void updateUserRoleUpdatesExistingUserRole() {
        Role userRole = Role.builder().id(1L).name("ROLE_USER").build();
        Role adminRole = Role.builder().id(2L).name("ROLE_ADMIN").build();
        User user = User.builder()
                .id(10L)
                .name("Dan")
                .email("dan@example.com")
                .passwordHash("hashed")
                .roles(Set.of(userRole))
                .build();

        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(roleRepository.findByName("ROLE_ADMIN")).thenReturn(Optional.of(adminRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthUserResponse updated = authService.updateUserRole(10L, "ADMIN");
        assertEquals("ROLE_ADMIN", updated.getRole());
    }
}

