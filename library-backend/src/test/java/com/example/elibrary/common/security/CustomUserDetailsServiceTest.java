package com.example.elibrary.common.security;

import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.model.UserStatus;
import com.example.elibrary.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    @Test
    @DisplayName("Tải thành công tài khoản ACTIVE bằng username hoặc email")
    void loadUserByUsername_ActiveUser_ReturnsUserDetails() {
        User activeUser = User.builder()
                .userId(1)
                .username("reader")
                .email("reader@elibrary.com")
                .password("hashedPassword")
                .role(Role.DOC_GIA)
                .status(UserStatus.ACTIVE)
                .build();

        when(userRepository.findByUsernameOrEmail("reader@elibrary.com", "reader@elibrary.com"))
                .thenReturn(Optional.of(activeUser));

        UserDetails details = customUserDetailsService.loadUserByUsername("reader@elibrary.com");

        assertEquals("reader", details.getUsername());
        assertTrue(details.isEnabled());
        assertTrue(details.isAccountNonLocked());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_DOC_GIA")));
    }

    @Test
    @DisplayName("Từ chối tài khoản BLOCKED bằng LockedException")
    void loadUserByUsername_BlockedUser_ThrowsLockedException() {
        User blockedUser = User.builder()
                .userId(2)
                .username("spammer")
                .email("spammer@elibrary.com")
                .password("hashedPassword")
                .role(Role.DOC_GIA)
                .status(UserStatus.BLOCKED)
                .build();

        when(userRepository.findByUsernameOrEmail("spammer", "spammer"))
                .thenReturn(Optional.of(blockedUser));

        assertThrows(LockedException.class, () -> customUserDetailsService.loadUserByUsername("spammer"));
    }

    @Test
    @DisplayName("Từ chối tài khoản INACTIVE bằng DisabledException")
    void loadUserByUsername_InactiveUser_ThrowsDisabledException() {
        User inactiveUser = User.builder()
                .userId(3)
                .username("inactive")
                .email("inactive@elibrary.com")
                .password("hashedPassword")
                .role(Role.DOC_GIA)
                .status(UserStatus.INACTIVE)
                .build();

        when(userRepository.findByUsernameOrEmail("inactive", "inactive"))
                .thenReturn(Optional.of(inactiveUser));

        assertThrows(DisabledException.class, () -> customUserDetailsService.loadUserByUsername("inactive"));
    }

    @Test
    @DisplayName("Không tìm thấy user ném UsernameNotFoundException")
    void loadUserByUsername_NotFound_ThrowsUsernameNotFoundException() {
        when(userRepository.findByUsernameOrEmail("ghost", "ghost")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> customUserDetailsService.loadUserByUsername("ghost"));
    }
}
