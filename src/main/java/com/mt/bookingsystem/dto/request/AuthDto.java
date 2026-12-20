package com.mt.bookingsystem.dto.request;

import com.mt.bookingsystem.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class AuthDto {
    public record RegisterRequest(@NotBlank @Email String email, @NotBlank @Size(min = 6) String password, @NotBlank String fullName, @NotBlank String confirmPassword) {
    }
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserResponse(Long id, String email, String fullName, User.Role role) {}
}
