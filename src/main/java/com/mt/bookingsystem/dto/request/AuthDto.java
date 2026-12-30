package com.mt.bookingsystem.dto.request;

import com.mt.bookingsystem.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDto {
    public record RegisterRequest(
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Email không đúng định dạng")
            String email,
            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
            String password,
            @NotBlank(message = "Họ và tên không được để trống")
            String fullName,
            @NotBlank(message = "Mật khẩu xác nhận không được để trống")
            String confirmPassword
    ) {
    }
    public record LoginRequest(
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Email không đúng định dạng")
            String email,
            @NotBlank(message = "Mật khẩu không được để trống")
            String password
    ) {}
    public record UserResponse(Long id, String email, String fullName, User.Role role) {}
}
