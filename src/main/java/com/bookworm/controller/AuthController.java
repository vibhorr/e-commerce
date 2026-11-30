package com.bookworm.controller;

import com.bookworm.dto.Dtos.AuthTokenDto;
import com.bookworm.dto.Dtos.GiftPointsDto;
import com.bookworm.dto.Dtos.LoginRequest;
import com.bookworm.dto.Dtos.RegisterRequest;
import com.bookworm.dto.Dtos.UserDto;
import com.bookworm.service.AuthService;
import com.bookworm.service.UserService;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/auth/login")
    public AuthTokenDto login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/users/me")
    public UserDto me(@AuthenticationPrincipal Long userId) {
        return userService.me(userId);
    }

    @GetMapping("/users/me/gift-points")
    public GiftPointsDto giftPoints(@AuthenticationPrincipal Long userId) {
        return userService.giftPoints(userId);
    }
}
