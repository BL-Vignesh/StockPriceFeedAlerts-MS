package com.portfolio.auth.controller;

import com.portfolio.auth.dto.request.ChangePasswordRequest;
import com.portfolio.auth.dto.request.LoginRequest;
import com.portfolio.auth.dto.request.UpdateProfileRequest;
import com.portfolio.auth.dto.response.ApiResponse;
import com.portfolio.auth.dto.response.LoginResponse;
import com.portfolio.auth.dto.response.ProfileResponse;
import com.portfolio.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Google-Token", required = false) String xGoogleToken,
            @RequestHeader(value = "googleIdToken", required = false) String googleIdTokenHeader,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        log.info("[API] POST /api/auth/login → emailOrUsername={}", request.getEmailOrUsername());

        String googleToken = null;
        if (xGoogleToken != null && !xGoogleToken.trim().isEmpty()) {
            googleToken = xGoogleToken;
        } else if (googleIdTokenHeader != null && !googleIdTokenHeader.trim().isEmpty()) {
            googleToken = googleIdTokenHeader;
        } else if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            googleToken = authorizationHeader.substring(7);
        }

        if (googleToken != null && !googleToken.trim().isEmpty()) {
            request.setGoogleIdToken(googleToken);
        }

        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile(Principal principal) {
        log.info("[API] GET /api/auth/profile → user={}", principal.getName());
        return ResponseEntity.ok(ApiResponse.success("Profile fetched", authService.getProfile(principal.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateProfile(
            Principal principal,
            @RequestBody UpdateProfileRequest request) {
        log.info("[API] PUT /api/auth/profile → user={}", principal.getName());
        return ResponseEntity.ok(ApiResponse.success("Profile updated", authService.updateProfile(principal.getName(), request)));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<LoginResponse>> changePassword(
            Principal principal,
            @RequestBody ChangePasswordRequest request) {
        log.info("[API] POST /api/auth/change-password → user={}", principal.getName());
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully", authService.changePassword(principal.getName(), request)));
    }
}
