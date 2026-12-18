package com.example.elibrary.auth.service;

import com.example.elibrary.auth.dto.AuthResponse;
import com.example.elibrary.auth.dto.LoginRequest;
import com.example.elibrary.auth.dto.PasswordChangeRequest;
import com.example.elibrary.auth.dto.RegisterRequest;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.exception.ResourceNotFoundException;
import com.example.elibrary.common.security.JwtTokenProvider;
import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.model.UserStatus;
import com.example.elibrary.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Transactional(readOnly = true)
    public AuthResponse authenticateUser(LoginRequest loginRequest) {
        String identifier = loginRequest.getUsername();
        log.info("Attempting to authenticate user: {}", identifier);

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            identifier,
                            loginRequest.getPassword()));

            SecurityContextHolder.getContext().setAuthentication(authentication);
            String token = tokenProvider.generateToken(authentication);

            User user = userRepository.findByUsernameOrEmail(identifier, identifier)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng: " + identifier));

            log.info("User authenticated successfully: {}", user.getUsername());
            return new AuthResponse(token, user.getUsername(), user.getRole(), user.getEmail());
        } catch (LockedException | DisabledException e) {
            log.warn("Restricted account login attempt for {}: {}", identifier, e.getMessage());
            throw e;
        } catch (AuthenticationException e) {
            if (e.getCause() instanceof LockedException lockedEx) {
                throw lockedEx;
            }
            if (e.getCause() instanceof DisabledException disabledEx) {
                throw disabledEx;
            }
            log.warn("Authentication failed for user: {}", identifier);
            throw new BadCredentialsException("Tên đăng nhập/email hoặc mật khẩu không chính xác");
        }
    }

    @Transactional
    @CacheEvict(value = { "users", "dashboardStats" }, allEntries = true)
    public User registerUser(RegisterRequest registerRequest) {
        log.info("Attempting to register user: {}", registerRequest.getUsername());

        validateRegisterRequest(registerRequest);

        if (userRepository.findByUsername(registerRequest.getUsername()).isPresent()) {
            throw new ResourceConflictException("Tên đăng nhập đã tồn tại");
        }

        if (userRepository.findByEmail(registerRequest.getEmail()).isPresent()) {
            throw new ResourceConflictException("Email đã được sử dụng");
        }

        User user = User.builder()
                .username(registerRequest.getUsername())
                .email(registerRequest.getEmail())
                .fullName(registerRequest.getFullName())
                .password(passwordEncoder.encode(registerRequest.getPassword()))
                .role(Role.DOC_GIA)
                .status(UserStatus.ACTIVE)
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered successfully: {}", savedUser.getUsername());
        return savedUser;
    }

    @Transactional
    public void changePassword(PasswordChangeRequest request) {
        log.info("Attempting to change password for current user");

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String currentUsername = auth.getName();

        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BadRequestException("Mật khẩu cũ không chính xác");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        log.info("Password changed successfully for user: {}", currentUsername);
    }

    private void validateRegisterRequest(RegisterRequest request) {
        if (!StringUtils.hasText(request.getUsername()) || request.getUsername().length() < 3) {
            throw new BadRequestException("Tên đăng nhập phải có ít nhất 3 ký tự");
        }

        if (!StringUtils.hasText(request.getEmail()) || !isValidEmail(request.getEmail())) {
            throw new BadRequestException("Email không hợp lệ");
        }

        if (!StringUtils.hasText(request.getPassword()) || request.getPassword().length() < 6) {
            throw new BadRequestException("Mật khẩu phải có ít nhất 6 ký tự");
        }
    }

    private boolean isValidEmail(String email) {
        return email.contains("@") && email.contains(".");
    }
}
