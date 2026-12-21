package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.dto.request.AuthDto;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    private Map<String,Object> buildAuthRespone(User user, String message) {
        Map<String,Object> userInfo = new HashMap<>();
        userInfo.put("id",user.getUserId());
        userInfo.put("email",user.getEmail());
        userInfo.put("fullName",user.getFullName());
        userInfo.put("role",user.getRole());
        Map<String,Object> data = new HashMap<>();
        data.put("user",userInfo);
        data.put("success", true);
        data.put("message", message);
        return data;
    }
    @PostMapping("/register")
    public ResponseEntity<Map<String,Object>> register(@Valid @RequestBody AuthDto.RegisterRequest request) {
        if(request.confirmPassword() == null || request.confirmPassword().trim().isEmpty())
            throw new IllegalStateException("Mật khẩu xác nhận không được để trống");
        if(!request.confirmPassword().equals(request.password())) throw new IllegalStateException("Mật khẩu xác nhận không chính xác");

        User saved = authService.register(request.email(),request.password(), request.fullName());
        return ResponseEntity.status(HttpStatus.CREATED).body(buildAuthRespone(saved, "Đăng ký thành công"));
    }

}
