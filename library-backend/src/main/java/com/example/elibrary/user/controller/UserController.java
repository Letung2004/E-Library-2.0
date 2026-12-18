package com.example.elibrary.user.controller;

import com.example.elibrary.auth.dto.PasswordChangeRequest;
import com.example.elibrary.auth.service.AuthService;
import com.example.elibrary.common.dto.ApiResponse;
import com.example.elibrary.document.dto.DocumentDto;
import com.example.elibrary.document.service.FavoriteService;
import com.example.elibrary.user.dto.UserDto;
import com.example.elibrary.user.dto.UserProfileUpdateRequest;
import com.example.elibrary.user.mapper.UserMapper;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/users")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Validated
@Slf4j
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final FavoriteService favoriteService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser() {
        log.info("Getting current user profile");
        User currentUser = userService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.success(UserMapper.toUserDto(currentUser)));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> updateCurrentUserProfile(
            @RequestBody @Valid UserProfileUpdateRequest updateRequest) {
        log.info("Updating current user profile");
        User updatedUser = userService.updateProfile(updateRequest);
        return ResponseEntity.ok(ApiResponse.success(UserMapper.toUserDto(updatedUser), "Cập nhật hồ sơ thành công"));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changeCurrentUserPassword(
            @RequestBody @Valid PasswordChangeRequest passwordRequest) {
        log.info("Changing password for current user");
        authService.changePassword(passwordRequest);
        return ResponseEntity.ok(ApiResponse.success(null, "Đổi mật khẩu thành công"));
    }

    @GetMapping("/me/favorites")
    public ResponseEntity<ApiResponse<List<DocumentDto>>> getMyFavoriteDocuments() {
        log.info("Getting favorite documents for current user");
        List<DocumentDto> dtos = favoriteService.getFavoriteDtosForCurrentUser();
        return ResponseEntity.ok(ApiResponse.success(dtos));
    }

    @PostMapping("/me/favorites/{documentId}")
    public ResponseEntity<ApiResponse<Void>> addDocumentToFavorites(@PathVariable Integer documentId) {
        favoriteService.addFavorite(documentId);
        return ResponseEntity.ok(ApiResponse.success(null, "Đã thêm vào danh sách yêu thích"));
    }

    @DeleteMapping("/me/favorites/{documentId}")
    public ResponseEntity<ApiResponse<Void>> removeDocumentFromFavorites(@PathVariable Integer documentId) {
        favoriteService.removeFavorite(documentId);
        return ResponseEntity.ok(ApiResponse.success(null, "Đã xóa khỏi danh sách yêu thích"));
    }
}
