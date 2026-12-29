package com.bookyourshow.userservice.service;

import com.bookyourshow.userservice.dto.AuthResponse;
import com.bookyourshow.userservice.dto.LoginRequest;
import com.bookyourshow.userservice.dto.RegisterRequest;
import com.bookyourshow.userservice.entity.User;
import com.bookyourshow.userservice.event.UserRegisteredEvent;
import com.bookyourshow.userservice.exception.ApiException;
import com.bookyourshow.userservice.repository.UserRepository;
import com.bookyourshow.userservice.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private static final String USER_REGISTERED_TOPIC = "user-registered";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        log.info("Registering user with email: {}", normalizedEmail);

        if (userRepository.existsByEmail(normalizedEmail)) {
            log.warn("Registration failed - email already exists: {}", normalizedEmail);
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(normalizedEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered successfully with id: {}", savedUser.getId());

        publishUserRegisteredEvent(savedUser);

        String accessToken = jwtUtil.generateToken(savedUser);
        return mapToResponse(savedUser, accessToken);
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        log.info("Login attempt for email: {}", normalizedEmail);

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> {
                    log.warn("Login failed - user not found for email: {}", normalizedEmail);
                    return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
                });

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("Login failed - invalid password for email: {}", normalizedEmail);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        log.info("User logged in successfully with id: {}", user.getId());

        String accessToken = jwtUtil.generateToken(user);
        return mapToResponse(user, accessToken);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private void publishUserRegisteredEvent(User user) {
        UserRegisteredEvent event = UserRegisteredEvent.builder()
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .build();

        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(USER_REGISTERED_TOPIC, String.valueOf(user.getId()), payload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish UserRegisteredEvent for userId: {}", user.getId(), ex);
                        } else {
                            log.info("Published UserRegisteredEvent for userId: {} to topic: {}",
                                    user.getId(), USER_REGISTERED_TOPIC);
                        }
                    });
        } catch (Exception ex) {
            log.error("Error while sending UserRegisteredEvent for userId: {}", user.getId(), ex);
        }
    }

    private AuthResponse mapToResponse(User user, String accessToken) {
        return AuthResponse.builder()
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .accessToken(accessToken)
                .build();
    }
}
