package com.example.elibrary.auth.controller;

import com.example.elibrary.auth.dto.AuthResponse;
import com.example.elibrary.auth.dto.LoginRequest;
import com.example.elibrary.auth.dto.RegisterRequest;
import com.example.elibrary.auth.service.AuthService;
import com.example.elibrary.common.dto.ApiResponse;
import com.example.elibrary.user.dto.UserDto;
import com.example.elibrary.user.mapper.UserMapper;
import com.example.elibrary.user.model.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        AuthResponse response = authService.authenticateUser(loginRequest);
        return ResponseEntity.ok(ApiResponse.success(response, "Đăng nhập thành công"));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserDto>> registerUser(@Valid @RequestBody RegisterRequest registerRequest) {
        User newUser = authService.registerUser(registerRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(UserMapper.toUserDto(newUser), "Đăng ký tài khoản thành công"));
    }
}
