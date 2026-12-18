package com.example.elibrary.user.service;

import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.exception.ResourceNotFoundException;
import com.example.elibrary.user.dto.AdminUserUpdateRequest;
import com.example.elibrary.user.dto.UserProfileUpdateRequest;
import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public User getCurrentUser() {
        log.debug("Getting current user from security context");
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ResourceNotFoundException("Không xác định được người dùng hiện tại");
        }
        String username = (authentication.getPrincipal() instanceof UserDetails userDetails)
                ? userDetails.getUsername()
                : authentication.getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng: " + username));
    }

    @Transactional
    @CacheEvict(value = "users", allEntries = true)
    public User updateProfile(UserProfileUpdateRequest updateRequest) {
        log.info("Updating user profile");
        User currentUser = getCurrentUser();

        if (!currentUser.getEmail().equals(updateRequest.getEmail()) &&
                userRepository.findByEmail(updateRequest.getEmail()).isPresent()) {
            throw new ResourceConflictException("Email đã được sử dụng");
        }

        currentUser.setEmail(updateRequest.getEmail());
        currentUser.setFullName(updateRequest.getFullName());

        User updatedUser = userRepository.save(currentUser);
        log.info("User profile updated successfully: {}", updatedUser.getUsername());
        return updatedUser;
    }

    @Transactional
    @CacheEvict(value = "users", allEntries = true)
    public User updateUserByAdmin(Integer userId, AdminUserUpdateRequest updateRequest) {
        log.info("Admin updating user: {}", userId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + userId));

        user.setRole(updateRequest.getRole());
        user.setStatus(updateRequest.getStatus());
        if (updateRequest.getFullName() != null) {
            user.setFullName(updateRequest.getFullName());
        }

        User updatedUser = userRepository.save(user);
        log.info("User updated by admin successfully: {}", updatedUser.getUsername());
        return updatedUser;
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "users", key = "'all_users_' + #pageable.pageNumber + '_' + #pageable.pageSize")
    public Page<User> findAllUsers(Pageable pageable) {
        log.info("Fetching all users with pagination");
        return userRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "users", key = "'all_users_list'")
    public List<User> findAllUsers() {
        log.info("Fetching all users as list");
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "users", key = "#id")
    public User findById(Integer id) {
        log.debug("Finding user by ID: {}", id);
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + id));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "users", key = "'username_' + #username")
    public User findByUsername(String username) {
        log.debug("Finding user by username: {}", username);
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng: " + username));
    }

    @Transactional
    @CacheEvict(value = { "users", "dashboardStats" }, allEntries = true)
    public void deleteUser(Integer userId) {
        log.info("Deleting user: {}", userId);
        User user = findById(userId);

        if (user.getRole() == Role.QUAN_TRI_VIEN) {
            throw new BadRequestException("Không thể xóa tài khoản quản trị viên");
        }

        userRepository.delete(user);
        log.info("User deleted successfully: {}", userId);
    }

    @Transactional(readOnly = true)
    public long countUsers() {
        return userRepository.count();
    }

    @Transactional(readOnly = true)
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }
}
