package com.example.elibrary.user.dto;

import com.example.elibrary.user.model.Role;
import com.example.elibrary.user.model.UserStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserUpdateRequest {

    @NotNull(message = "Vai trò không được để trống")
    private Role role;

    @NotNull(message = "Trạng thái tài khoản không được để trống")
    private UserStatus status;

    @Size(max = 100, message = "Họ tên không được vượt quá 100 ký tự")
    private String fullName;
}
