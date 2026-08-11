package com.portfolio.user.service;

import com.portfolio.user.client.PortfolioClient;
import com.portfolio.user.dto.request.RegisterRequest;
import com.portfolio.user.dto.response.RegisterResponse;
import com.portfolio.user.entities.User;
import com.portfolio.user.exception.UserAlreadyExistsException;
import com.portfolio.user.exception.ResourceNotFoundException;
import com.portfolio.user.repository.UserRepository;
import com.portfolio.user.util.PasswordValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PortfolioClient portfolioClient;

    public RegisterResponse register(RegisterRequest request) {
        log.info("[REGISTER] Attempt → username={} email={}", request.getUsername(), request.getEmail());

        boolean isGoogleRegister = request.getGoogleIdToken() != null && !request.getGoogleIdToken().trim().isEmpty();

        if (isGoogleRegister) {
            verifyGoogleToken(request.getGoogleIdToken(), request.getEmail());
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            if (isGoogleRegister) {
                User existingUser = userRepository.findByEmail(request.getEmail()).get();
                log.info("[REGISTER] User already registered via Google. Returning success for email={}", request.getEmail());
                return RegisterResponse.builder()
                        .userId(existingUser.getId())
                        .username(existingUser.getUsername())
                        .email(existingUser.getEmail())
                        .message("User already registered via Google.")
                        .build();
            } else {
                log.warn("[REGISTER] Failed → Email already exists: {}", request.getEmail());
                throw new UserAlreadyExistsException("Email already registered: " + request.getEmail());
            }
        }

        if (userRepository.existsByUsername(request.getUsername())) {
            log.warn("[REGISTER] Failed → Username already exists: {}", request.getUsername());
            throw new UserAlreadyExistsException("Username already taken: " + request.getUsername());
        }

        if (!isGoogleRegister) {
            if (!PasswordValidator.isValid(request.getPassword())) {
                String reason = PasswordValidator.getFailureReason(request.getPassword());
                log.warn("[REGISTER] Failed → Password validation: {}", reason);
                throw new IllegalArgumentException(reason);
            }
        }

        String encryptedPassword = passwordEncoder.encode(request.getPassword());
        log.debug("[REGISTER] Password encrypted successfully for user={}", request.getUsername());

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(encryptedPassword)
                .isGoogleUser(isGoogleRegister)
                .build();

        User savedUser = userRepository.save(user);
        log.info("[REGISTER] Success → userId={} username={} email={}",
                savedUser.getId(), savedUser.getUsername(), savedUser.getEmail());

        return RegisterResponse.builder()
                .userId(savedUser.getId())
                .username(savedUser.getUsername())
                .email(savedUser.getEmail())
                .message("Registration successful! Please login.")
                .build();
    }

    @Transactional
    public void deleteUser(String username, String authHeader) {
        log.info("[DELETE USER] Deleting user: {}", username);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        // Cascade delete portfolio holdings via Feign
        try {
            portfolioClient.deleteUserPortfolios(user.getId(), authHeader);
            log.info("[DELETE USER] Successfully deleted portfolio entries for userId={}", user.getId());
        } catch (Exception e) {
            log.error("[DELETE USER] Failed to clear portfolios for userId={}: {}", user.getId(), e.getMessage());
            throw new RuntimeException("Could not cascade delete user portfolios: " + e.getMessage());
        }

        // Delete user
        userRepository.delete(user);
        log.info("[DELETE USER] User deleted successfully: {}", username);
    }

    @SuppressWarnings("unchecked")
    private void verifyGoogleToken(String idToken, String expectedEmail) {
        log.info("[GOOGLE-AUTH] Verifying ID token for email={}", expectedEmail);
        try {
            Map<String, Object> response = fetchGoogleTokenInfo(idToken);
            if (response == null || response.containsKey("error")) {
                String error = response != null ? (String) response.get("error_description") : "Empty response";
                log.warn("[GOOGLE-AUTH] Validation failed → {}", error);
                throw new IllegalArgumentException("Invalid Google ID token");
            }

            String iss = (String) response.get("iss");
            if (!"accounts.google.com".equals(iss) && !"https://accounts.google.com".equals(iss)) {
                log.warn("[GOOGLE-AUTH] Validation failed → Invalid issuer: {}", iss);
                throw new IllegalArgumentException("Invalid token issuer");
            }

            String email = (String) response.get("email");
            if (email == null || !email.equalsIgnoreCase(expectedEmail)) {
                log.warn("[GOOGLE-AUTH] Validation failed → Email mismatch. Token email: {}, Expected: {}", email, expectedEmail);
                throw new IllegalArgumentException("Google email does not match the registration email");
            }

            Object emailVerifiedObj = response.get("email_verified");
            boolean emailVerified = "true".equals(emailVerifiedObj) || Boolean.TRUE.equals(emailVerifiedObj);
            if (!emailVerified) {
                log.warn("[GOOGLE-AUTH] Validation failed → Email is not verified by Google");
                throw new IllegalArgumentException("Google email is not verified");
            }

            String expStr = (String) response.get("exp");
            if (expStr != null) {
                long exp = Long.parseLong(expStr);
                if (System.currentTimeMillis() / 1000 > exp) {
                    log.warn("[GOOGLE-AUTH] Validation failed → Token expired");
                    throw new IllegalArgumentException("Google ID token has expired");
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[GOOGLE-AUTH] Error contacting Google tokeninfo API", e);
            throw new RuntimeException("Google verification service unavailable: " + e.getMessage());
        }
    }

    public boolean userExists(Long userId) {
        return userRepository.existsById(userId);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchGoogleTokenInfo(String idToken) {
        RestTemplate restTemplate = new RestTemplate();
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken;
        return restTemplate.getForObject(url, Map.class);
    }
}
