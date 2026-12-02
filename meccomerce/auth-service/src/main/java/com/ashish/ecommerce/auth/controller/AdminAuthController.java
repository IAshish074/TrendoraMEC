package com.ashish.ecommerce.auth.controller;

import com.ashish.ecommerce.auth.dto.AdminCreateUserRequest;
import com.ashish.ecommerce.auth.dto.AdminUpdateRoleRequest;
import com.ashish.ecommerce.auth.dto.AuthUserResponse;
import com.ashish.ecommerce.auth.service.AuthService;
import com.ashish.ecommerce.common.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/auth/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuthController {

    private final AuthService authService;

    public AdminAuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<AuthUserResponse>> getAllUsers() {
        return ResponseEntity.ok(authService.getAllUsers());
    }

    @PostMapping
    public ResponseEntity<AuthUserResponse> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        AuthUserResponse created = authService.createUserByAdmin(request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}/role")
    public ResponseEntity<AuthUserResponse> updateUserRole(@PathVariable Long id,
                                                           @Valid @RequestBody AdminUpdateRoleRequest request) {
        return ResponseEntity.ok(authService.updateUserRole(id, request.getRole()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> deleteUser(@PathVariable Long id, HttpServletRequest servletRequest) {
        authService.deleteUser(id);
        ApiResponse<String> response = ApiResponse.<String>builder()
                .success(true)
                .message("User deleted successfully")
                .data("Deleted")
                .timestamp(LocalDateTime.now())
                .path(servletRequest.getRequestURI())
                .build();
        return ResponseEntity.ok(response);
    }
}

