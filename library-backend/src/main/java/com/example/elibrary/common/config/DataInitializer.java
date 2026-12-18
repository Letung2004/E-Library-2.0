package com.example.elibrary.common.config;

import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.model.UserStatus;
import com.example.elibrary.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.init.enabled:true}")
    private boolean initEnabled;

    @Value("${app.init.admin-password:admin123}")
    private String adminPassword;

    @Value("${app.init.reader-password:reader123}")
    private String readerPassword;

    @Override
    public void run(String... args) {
        if (!initEnabled) {
            log.info("Seed data initialization is disabled");
            return;
        }
        initializeDefaultUsers();
    }

    private void initializeDefaultUsers() {
        if (userRepository.findByUsername("admin").isEmpty() && StringUtils.hasText(adminPassword)) {
            User admin = User.builder()
                    .username("admin")
                    .email("admin@elibrary.com")
                    .password(passwordEncoder.encode(adminPassword))
                    .role(Role.QUAN_TRI_VIEN)
                    .status(UserStatus.ACTIVE)
                    .fullName("System Administrator")
                    .build();

            userRepository.save(admin);
            log.info("Default admin account initialized (username: admin)");
        }

        if (userRepository.findByUsername("reader").isEmpty() && StringUtils.hasText(readerPassword)) {
            User reader = User.builder()
                    .username("reader")
                    .email("reader@elibrary.com")
                    .password(passwordEncoder.encode(readerPassword))
                    .role(Role.DOC_GIA)
                    .status(UserStatus.ACTIVE)
                    .fullName("Test Reader")
                    .build();

            userRepository.save(reader);
            log.info("Default reader account initialized (username: reader)");
        }
    }
}
