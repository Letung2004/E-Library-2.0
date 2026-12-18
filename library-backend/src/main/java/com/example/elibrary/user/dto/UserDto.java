package com.example.elibrary.user.dto;

import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDto {
    private Integer userId;
    private String username;
    private String email;
    private String fullName;
    private Role role;
    private UserStatus status;
}
