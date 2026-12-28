package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.UpdateUserRequest;
import com.apnidukan.apnidukan.dto.response.UserResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {
    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public UserResponse currentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return authService.currentUser(principal.id());
    }

    @PutMapping
    public UserResponse updateCurrentUser(@AuthenticationPrincipal UserPrincipal principal,
                                          @Valid @RequestBody UpdateUserRequest request) {
        return authService.updateCurrentUser(principal.id(), request);
    }
}
