package com.portfolio.auth.service;

import com.portfolio.auth.dto.request.LoginRequest;
import com.portfolio.auth.dto.request.ChangePasswordRequest;
import com.portfolio.auth.dto.request.UpdateProfileRequest;
import com.portfolio.auth.dto.response.LoginResponse;
import com.portfolio.auth.dto.response.ProfileResponse;
import com.portfolio.auth.entities.User;
import com.portfolio.auth.exception.InvalidCredentialsException;
import com.portfolio.auth.exception.UserAlreadyExistsException;
import com.portfolio.auth.repository.UserRepository;
import com.portfolio.auth.security.JwtUtil;
import com.portfolio.auth.util.PasswordValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse login(LoginRequest request) {
        log.info("[LOGIN] Attempt → emailOrUsername={}", request.getEmailOrUsername());

        boolean isGoogleLogin = request.getGoogleIdToken() != null && !request.getGoogleIdToken().trim().isEmpty();

        Optional<User> userOpt = userRepository.findByEmail(request.getEmailOrUsername())
                .or(() -> userRepository.findByUsername(request.getEmailOrUsername()));

        User user = userOpt.orElseThrow(() -> {
            log.warn("[LOGIN] Failed → User not found: {}", request.getEmailOrUsername());
            return new InvalidCredentialsException("Invalid email/username or password");
        });

        if (isGoogleLogin) {
            verifyGoogleToken(request.getGoogleIdToken(), user.getEmail());
        } else {
            if (user.isGoogleUser()) {
                log.warn("[LOGIN] Failed → Password login attempt on Google-only user: {}", user.getEmail());
                throw new InvalidCredentialsException("This account is registered via Google. Please sign in using Google.");
            }

            if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                log.warn("[LOGIN] Failed → Incorrect password for user: {}", user.getUsername());
                throw new InvalidCredentialsException("Invalid email/username or password");
            }
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        log.info("[LOGIN] Success → userId={} username={}", user.getId(), user.getUsername());

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .build();
    }

    public ProfileResponse getProfile(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found: " + username));

        return ProfileResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .phone(user.getPhone())
                .address(user.getAddress())
                .build();
    }

    public ProfileResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found: " + username));

        user.setDisplayName(request.getDisplayName());
        user.setPhone(request.getPhone());
        user.setAddress(request.getAddress());
        
        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
             if (userRepository.existsByEmail(request.getEmail())) {
                 throw new UserAlreadyExistsException("Email already taken: " + request.getEmail());
             }
             user.setEmail(request.getEmail());
        }

        User savedUser = userRepository.save(user);
        
        return ProfileResponse.builder()
                .userId(savedUser.getId())
                .username(savedUser.getUsername())
                .email(savedUser.getEmail())
                .displayName(savedUser.getDisplayName())
                .phone(savedUser.getPhone())
                .address(savedUser.getAddress())
                .build();
    }

    public LoginResponse changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found: " + username));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Current password is incorrect");
        }

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("New password and confirm password do not match");
        }
        
        if (!PasswordValidator.isValid(request.getNewPassword())) {
            throw new IllegalArgumentException(PasswordValidator.getFailureReason(request.getNewPassword()));
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .build();
    }

    @SuppressWarnings("unchecked")
    private void verifyGoogleToken(String idToken, String expectedEmail) {
        log.info("[GOOGLE-AUTH] Verifying ID token for email={}", expectedEmail);
        try {
            Map<String, Object> response = fetchGoogleTokenInfo(idToken);
            if (response == null || response.containsKey("error")) {
                String error = response != null ? (String) response.get("error_description") : "Empty response";
                log.warn("[GOOGLE-AUTH] Validation failed → {}", error);
                throw new InvalidCredentialsException("Invalid Google ID token");
            }

            String iss = (String) response.get("iss");
            if (!"accounts.google.com".equals(iss) && !"https://accounts.google.com".equals(iss)) {
                log.warn("[GOOGLE-AUTH] Validation failed → Invalid issuer: {}", iss);
                throw new InvalidCredentialsException("Invalid token issuer");
            }

            String email = (String) response.get("email");
            if (email == null || !email.equalsIgnoreCase(expectedEmail)) {
                log.warn("[GOOGLE-AUTH] Validation failed → Email mismatch. Token email: {}, Expected: {}", email, expectedEmail);
                throw new InvalidCredentialsException("Google email does not match the registration email");
            }

            Object emailVerifiedObj = response.get("email_verified");
            boolean emailVerified = "true".equals(emailVerifiedObj) || Boolean.TRUE.equals(emailVerifiedObj);
            if (!emailVerified) {
                log.warn("[GOOGLE-AUTH] Validation failed → Email is not verified by Google");
                throw new InvalidCredentialsException("Google email is not verified");
            }

            String expStr = (String) response.get("exp");
            if (expStr != null) {
                long exp = Long.parseLong(expStr);
                if (System.currentTimeMillis() / 1000 > exp) {
                    log.warn("[GOOGLE-AUTH] Validation failed → Token expired");
                    throw new InvalidCredentialsException("Google ID token has expired");
                }
            }
            log.info("[GOOGLE-AUTH] Token verified successfully for email={}", expectedEmail);
        } catch (InvalidCredentialsException ice) {
            throw ice;
        } catch (Exception e) {
            log.error("[GOOGLE-AUTH] Error contacting Google tokeninfo API", e);
            throw new InvalidCredentialsException("Google verification service unavailable: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchGoogleTokenInfo(String idToken) {
        RestTemplate restTemplate = new RestTemplate();
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken;
        return restTemplate.getForObject(url, Map.class);
    }
}
