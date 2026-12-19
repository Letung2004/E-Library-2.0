package com.example.elibrary.common.config;

import com.example.elibrary.common.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration)
            throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(this::configureAuthorization)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void configureAuthorization(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth
                // 1. Swagger UI, OpenAPI & Health Check endpoints (Public)
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()

                // 2. Authentication endpoints (Public)
                .requestMatchers("/auth/**").permitAll()

                // 3. Admin-only endpoints (GET /documents/stats MUST precede GET /documents/**)
                .requestMatchers(HttpMethod.GET, "/documents/stats").hasRole("QUAN_TRI_VIEN")
                .requestMatchers(HttpMethod.POST, "/documents", "/categories").hasRole("QUAN_TRI_VIEN")
                .requestMatchers(HttpMethod.PUT, "/documents/**", "/categories/**").hasRole("QUAN_TRI_VIEN")
                .requestMatchers(HttpMethod.DELETE, "/documents/**", "/categories/**").hasRole("QUAN_TRI_VIEN")
                .requestMatchers("/admin/**", "/reports/**").hasRole("QUAN_TRI_VIEN")

                // 3b. Phase 2 AI RAG endpoints (Admin-only ingest; authenticated users for status & chat)
                .requestMatchers(HttpMethod.POST, "/ai/documents/*/ingest").hasRole("QUAN_TRI_VIEN")
                .requestMatchers("/ai/**").authenticated()

                // 4. Public read / download / view / preview endpoints
                .requestMatchers(HttpMethod.GET, "/documents/**", "/categories", "/categories/**").permitAll()

                // 5. Authenticated user endpoints
                .requestMatchers("/users/**").authenticated()
                .anyRequest().authenticated();
    }
}
