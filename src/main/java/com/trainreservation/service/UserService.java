package com.trainreservation.service;

import com.trainreservation.dto.RegisterRequest;
import com.trainreservation.entity.User;
import com.trainreservation.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class UserService {

    public static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String normalizedLoginId = normalizeLoginId(request.getLoginId());
        if (userRepository.existsByLoginId(normalizedLoginId)) {
            throw new DuplicateLoginIdException(normalizedLoginId);
        }

        if (request.getPassword() == null
                || request.getPassword().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException("Password must be at most 72 bytes");
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user = new User(
                request.getFullName().trim(),
                normalizedLoginId,
                encodedPassword,
                LocalDateTime.now(clock)
        );
        return userRepository.save(user);
    }

    public static String normalizeLoginId(String loginId) {
        return loginId == null ? "" : loginId.trim().toLowerCase(Locale.ROOT);
    }
}
