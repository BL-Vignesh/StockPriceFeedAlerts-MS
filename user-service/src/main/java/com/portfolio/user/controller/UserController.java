package com.portfolio.user.controller;

import com.portfolio.user.dto.request.RegisterRequest;
import com.portfolio.user.dto.response.ApiResponse;
import com.portfolio.user.dto.response.RegisterResponse;
import com.portfolio.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Google-Token", required = false) String xGoogleToken,
            @RequestHeader(value = "googleIdToken", required = false) String googleIdTokenHeader,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        log.info("[API] POST /api/users/register → username={}", request.getUsername());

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

        RegisterResponse response = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> deleteSelf(
            Principal principal,
            @RequestHeader("Authorization") String authHeader) {
        log.info("[API] DELETE /api/users/me → user={}", principal.getName());
        userService.deleteUser(principal.getName(), authHeader);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully"));
    }

    @GetMapping("/{userId}/exists")
    public boolean checkUserExists(@PathVariable Long userId) {
        log.info("[API] checkUserExists for userId={}", userId);
        return userService.userExists(userId);
    }
}
