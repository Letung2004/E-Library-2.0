package com.example.elibrary.auth.dto;

import com.example.elibrary.user.model.Role;
import lombok.Data;

@Data
public class AuthResponse {
    private String accessToken;
    private String tokenType = "Bearer";
    private String username;
    private Role role;
    private String email;

    public AuthResponse(String accessToken) {
        this.accessToken = accessToken;
    }

    public AuthResponse(String accessToken, String username, Role role, String email) {
        this.accessToken = accessToken;
        this.username = username;
        this.role = role;
        this.email = email;
    }
}
