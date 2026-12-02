package com.ashish.ecommerce.user.client;

import com.ashish.ecommerce.common.exception.ApiException;
import com.ashish.ecommerce.user.dto.AuthUserDto;
import com.ashish.ecommerce.user.dto.CreateUserRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class AuthServiceClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String authServiceUrl;

    public AuthServiceClient(RestTemplateBuilder restTemplateBuilder,
                             ObjectMapper objectMapper,
                             @Value("${auth-service.url:http://127.0.0.1:8081}") String authServiceUrl) {
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
        this.authServiceUrl = authServiceUrl;
    }

    public AuthUserDto createUser(CreateUserRequest request, String authorizationHeader) {
        HttpHeaders headers = buildHeaders(authorizationHeader);
        HttpEntity<CreateUserRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<AuthUserDto> response = restTemplate.exchange(
                    authServiceUrl + "/api/auth/admin/users",
                    HttpMethod.POST,
                    entity,
                    AuthUserDto.class
            );
            if (response.getBody() == null) {
                throw new ApiException("Empty response from authentication service", 502);
            }
            return response.getBody();
        } catch (HttpStatusCodeException ex) {
            throw toApiException(ex, "Failed to create user in authentication service");
        } catch (RestClientException ex) {
            log.error("Unable to reach auth-service when creating user: {}", ex.getMessage());
            throw new ApiException("Authentication service is unavailable. Please try again.", 503);
        }
    }

    public List<AuthUserDto> getAllUsers(String authorizationHeader) {
        HttpHeaders headers = buildHeaders(authorizationHeader);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<List<AuthUserDto>> response = restTemplate.exchange(
                authServiceUrl + "/api/auth/admin/users",
                HttpMethod.GET,
                entity,
                new ParameterizedTypeReference<>() {}
        );
        return response.getBody() != null ? response.getBody() : List.of();
    }

    public void updateUserRole(Long userId, String role, String authorizationHeader) {
        HttpHeaders headers = buildHeaders(authorizationHeader);
        HttpEntity<Map<String, String>> entity = new HttpEntity<>(Map.of("role", role), headers);

        try {
            restTemplate.exchange(
                    authServiceUrl + "/api/auth/admin/users/" + userId + "/role",
                    HttpMethod.PUT,
                    entity,
                    AuthUserDto.class
            );
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                log.warn("User {} not found in auth-service during role update", userId);
                return;
            }
            throw toApiException(ex, "Failed to update user role in authentication service");
        } catch (RestClientException ex) {
            log.error("Unable to reach auth-service when updating role for user {}: {}", userId, ex.getMessage());
            throw new ApiException("Authentication service is unavailable. Please try again.", 503);
        }
    }

    public void deleteUser(Long userId, String authorizationHeader) {
        HttpHeaders headers = buildHeaders(authorizationHeader);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            restTemplate.exchange(
                    authServiceUrl + "/api/auth/admin/users/" + userId,
                    HttpMethod.DELETE,
                    entity,
                    Void.class
            );
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                log.warn("User {} not found in auth-service during deletion", userId);
                return;
            }
            throw toApiException(ex, "Failed to delete user in authentication service");
        } catch (RestClientException ex) {
            log.error("Unable to reach auth-service when deleting user {}: {}", userId, ex.getMessage());
            throw new ApiException("Authentication service is unavailable. Please try again.", 503);
        }
    }

    private HttpHeaders buildHeaders(String authorizationHeader) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (authorizationHeader != null && !authorizationHeader.isBlank()) {
            headers.set(HttpHeaders.AUTHORIZATION, authorizationHeader);
        }
        return headers;
    }

    private ApiException toApiException(HttpStatusCodeException ex, String fallbackMessage) {
        String message = fallbackMessage;
        try {
            String body = ex.getResponseBodyAsString();
            if (body != null && !body.isBlank()) {
                JsonNode node = objectMapper.readTree(body);
                if (node.hasNonNull("message") && !node.get("message").asText().isBlank()) {
                    message = node.get("message").asText();
                }
            }
        } catch (Exception ignored) {
        }
        return new ApiException(message, ex.getStatusCode().value());
    }
}

