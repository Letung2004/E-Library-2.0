package com.example.elibrary.user.controller;

import com.example.elibrary.common.dto.ApiResponse;
import com.example.elibrary.user.dto.AdminUserUpdateRequest;
import com.example.elibrary.user.dto.UserDto;
import com.example.elibrary.user.mapper.UserMapper;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('QUAN_TRI_VIEN')")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserDto>>> getAllUsers() {
        List<User> users = userService.findAllUsers();
        List<UserDto> userDtos = users.stream()
                .map(UserMapper::toUserDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(userDtos));
    }

    @PutMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<UserDto>> updateUser(
            @PathVariable Integer userId,
            @Valid @RequestBody AdminUserUpdateRequest updateRequest) {
        User updatedUser = userService.updateUserByAdmin(userId, updateRequest);
        return ResponseEntity.ok(
                ApiResponse.success(UserMapper.toUserDto(updatedUser), "Cập nhật thông tin người dùng thành công"));
    }
}
