package com.example.elibrary.auth.service;

import com.example.elibrary.auth.dto.AuthResponse;
import com.example.elibrary.auth.dto.LoginRequest;
import com.example.elibrary.auth.dto.PasswordChangeRequest;
import com.example.elibrary.auth.dto.RegisterRequest;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.security.JwtTokenProvider;
import com.example.elibrary.user.dto.UserDto;
import com.example.elibrary.user.mapper.UserMapper;
import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.model.UserStatus;
import com.example.elibrary.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    @InjectMocks
    private AuthService authService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Đăng nhập thành công bằng username trả về AuthResponse đầy đủ")
    void authenticateUser_WithUsername_ReturnsAuthResponse() {
        LoginRequest request = new LoginRequest("reader", "reader123");
        Authentication authentication = mock(Authentication.class);
        User user = User.builder()
                .userId(2)
                .username("reader")
                .email("reader@elibrary.com")
                .fullName("Test Reader")
                .role(Role.DOC_GIA)
                .status(UserStatus.ACTIVE)
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(tokenProvider.generateToken(authentication)).thenReturn("jwt-token-123");
        when(userRepository.findByUsernameOrEmail("reader", "reader")).thenReturn(Optional.of(user));

        AuthResponse response = authService.authenticateUser(request);

        assertNotNull(response);
        assertEquals("jwt-token-123", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals("reader", response.getUsername());
        assertEquals("reader@elibrary.com", response.getEmail());
        assertEquals(Role.DOC_GIA, response.getRole());
    }

    @Test
    @DisplayName("Đăng nhập thành công bằng email sử dụng findByUsernameOrEmail không bị lỗi")
    void authenticateUser_WithEmail_FindsUserByEmailAndReturnsAuthResponse() {
        LoginRequest request = new LoginRequest("reader@elibrary.com", "reader123");
        Authentication authentication = mock(Authentication.class);
        User user = User.builder()
                .userId(2)
                .username("reader")
                .email("reader@elibrary.com")
                .role(Role.DOC_GIA)
                .status(UserStatus.ACTIVE)
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(tokenProvider.generateToken(authentication)).thenReturn("jwt-email-token");
        when(userRepository.findByUsernameOrEmail("reader@elibrary.com", "reader@elibrary.com"))
                .thenReturn(Optional.of(user));

        AuthResponse response = authService.authenticateUser(request);

        assertEquals("jwt-email-token", response.getAccessToken());
        assertEquals("reader", response.getUsername());
        assertEquals("reader@elibrary.com", response.getEmail());
        verify(userRepository).findByUsernameOrEmail("reader@elibrary.com", "reader@elibrary.com");
    }

    @Test
    @DisplayName("Đăng nhập sai mật khẩu ném BadCredentialsException")
    void authenticateUser_WrongPassword_ThrowsBadCredentialsException() {
        LoginRequest request = new LoginRequest("reader", "wrongpass");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> authService.authenticateUser(request));
    }

    @Test
    @DisplayName("Đăng nhập tài khoản BLOCKED (bọc trong InternalAuthenticationServiceException) ném LockedException")
    void authenticateUser_BlockedAccount_ThrowsLockedException() {
        LoginRequest request = new LoginRequest("blocked_user", "password123");
        LockedException lockedCause = new LockedException("Tài khoản đã bị khóa");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new InternalAuthenticationServiceException(lockedCause.getMessage(), lockedCause));

        assertThrows(LockedException.class, () -> authService.authenticateUser(request));
    }

    @Test
    @DisplayName("Đăng nhập tài khoản INACTIVE ném DisabledException")
    void authenticateUser_InactiveAccount_ThrowsDisabledException() {
        LoginRequest request = new LoginRequest("inactive_user", "password123");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new DisabledException("Tài khoản chưa kích hoạt"));

        assertThrows(DisabledException.class, () -> authService.authenticateUser(request));
    }

    @Test
    @DisplayName("Đăng ký tài khoản mới lưu đầy đủ fullName, mã hóa mật khẩu và map đúng sang UserDto")
    void registerUser_ValidRequest_SavesFullNameAndMapsToUserDto() {
        RegisterRequest request = new RegisterRequest(
                "nguyenvana",
                "password123",
                "vana@example.com",
                "Nguyễn Văn A");

        when(userRepository.findByUsername("nguyenvana")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("vana@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("$2a$12$encodedHash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setUserId(10);
            return saved;
        });

        User savedUser = authService.registerUser(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User captured = userCaptor.getValue();

        assertEquals("nguyenvana", captured.getUsername());
        assertEquals("vana@example.com", captured.getEmail());
        assertEquals("Nguyễn Văn A", captured.getFullName());
        assertEquals("$2a$12$encodedHash", captured.getPassword());
        assertEquals(Role.DOC_GIA, captured.getRole());
        assertEquals(UserStatus.ACTIVE, captured.getStatus());

        UserDto dto = UserMapper.toUserDto(savedUser);
        assertEquals(10, dto.getUserId());
        assertEquals("Nguyễn Văn A", dto.getFullName());
    }

    @Test
    @DisplayName("Đăng ký trùng username ném ResourceConflictException")
    void registerUser_DuplicateUsername_ThrowsResourceConflictException() {
        RegisterRequest request = new RegisterRequest("admin", "password123", "new@example.com", "Admin Dup");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(new User()));

        assertThrows(ResourceConflictException.class, () -> authService.registerUser(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Đăng ký trùng email ném ResourceConflictException")
    void registerUser_DuplicateEmail_ThrowsResourceConflictException() {
        RegisterRequest request = new RegisterRequest("newuser", "password123", "admin@elibrary.com", "Email Dup");
        when(userRepository.findByUsername("newuser")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("admin@elibrary.com")).thenReturn(Optional.of(new User()));

        assertThrows(ResourceConflictException.class, () -> authService.registerUser(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Đổi mật khẩu thành công khi mật khẩu cũ khớp")
    void changePassword_CorrectOldPassword_UpdatesEncodedPassword() {
        Authentication auth = new UsernamePasswordAuthenticationToken("reader", null);
        SecurityContextHolder.getContext().setAuthentication(auth);

        User user = User.builder()
                .userId(2)
                .username("reader")
                .password("oldEncodedHash")
                .build();

        when(userRepository.findByUsername("reader")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldPass123", "oldEncodedHash")).thenReturn(true);
        when(passwordEncoder.encode("newPass456")).thenReturn("newEncodedHash");

        authService.changePassword(new PasswordChangeRequest("oldPass123", "newPass456"));

        assertEquals("newEncodedHash", user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Đổi mật khẩu thất bại khi sai mật khẩu cũ ném BadRequestException")
    void changePassword_WrongOldPassword_ThrowsBadRequestException() {
        Authentication auth = new UsernamePasswordAuthenticationToken("reader", null);
        SecurityContextHolder.getContext().setAuthentication(auth);

        User user = User.builder()
                .userId(2)
                .username("reader")
                .password("oldEncodedHash")
                .build();

        when(userRepository.findByUsername("reader")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongOldPass", "oldEncodedHash")).thenReturn(false);

        assertThrows(BadRequestException.class,
                () -> authService.changePassword(new PasswordChangeRequest("wrongOldPass", "newPass456")));
        verify(userRepository, never()).save(any());
    }
}
