package com.bookworm.service;

import com.bookworm.dto.Dtos.AuthTokenDto;
import com.bookworm.dto.Dtos.LoginRequest;
import com.bookworm.dto.Dtos.RegisterRequest;
import com.bookworm.dto.Dtos.UserDto;
import com.bookworm.entity.User;
import com.bookworm.exception.ApiException;
import com.bookworm.repository.UserRepository;
import com.bookworm.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Mapper mapper;
    private final int welcomeGiftPoints;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       Mapper mapper, @Value("${bookworm.welcome-gift-points}") int welcomeGiftPoints) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mapper = mapper;
        this.welcomeGiftPoints = welcomeGiftPoints;
    }

    public UserDto register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw ApiException.conflict("E-mail already registered");
        }
        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail().toLowerCase());
        user.setPhone(request.getPhone());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setGiftPoints(welcomeGiftPoints);
        return mapper.toDto(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public AuthTokenDto login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.getEmail())
                .filter(u -> passwordEncoder.matches(request.getPassword(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid e-mail or password"));
        return AuthTokenDto.builder()
                .accessToken(jwtService.generate(user.getId(), user.getEmail()))
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .build();
    }
}
