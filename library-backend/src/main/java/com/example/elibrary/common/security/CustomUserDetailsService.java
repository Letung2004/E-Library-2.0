package com.example.elibrary.common.security;

import com.example.elibrary.user.model.User;
import com.example.elibrary.user.model.UserStatus;
import com.example.elibrary.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String usernameOrEmail) throws UsernameNotFoundException {
        User user = userRepository.findByUsernameOrEmail(usernameOrEmail, usernameOrEmail)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Không tìm thấy người dùng với tên đăng nhập hoặc email: " + usernameOrEmail));

        if (user.getStatus() == UserStatus.BLOCKED) {
            throw new LockedException("Tài khoản đã bị khóa: " + usernameOrEmail);
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Tài khoản chưa kích hoạt hoặc đã ngừng hoạt động: " + usernameOrEmail);
        }

        List<GrantedAuthority> authorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                true, // enabled (ACTIVE only)
                true, // accountNonExpired
                true, // credentialsNonExpired
                true, // accountNonLocked (BLOCKED already rejected above)
                authorities);
    }
}
