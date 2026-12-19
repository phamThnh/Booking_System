package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.dto.request.AuthDto;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(AuthService authService,PasswordEncoder passwordEncoder) {
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
    }

    private Map<String,Object> buildAuthRespone(User user, String message) {
        Map<String,Object> data = new HashMap<>();
        data.put("user",user);
        data.put("success", true);
        data.put("message", message);
        return data;
    }
    @PostMapping("/register")
    public ResponseEntity<Map<String,Object>> register(@Validated @RequestBody AuthDto authDto) {
        if(authDto.getConfirmPassword() == null || authDto.getConfirmPassword().trim().isEmpty())
            throw new IllegalStateException("Mật khẩu xác nhận không được để trống");
        if(!authDto.getConfirmPassword().equals(authDto.getPassword())) throw new IllegalStateException("Mật khẩu xác nhận không chính xác");

        User saved = authService.register(authDto.getEmail(),authDto.getPassword(), authDto.getFullName());
        return ResponseEntity.status(HttpStatus.CREATED).body(buildAuthRespone(saved, "Đăng ký thành công"));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String,Object>> login(@Validated @RequestBody AuthDto authDto) {
        User user = authService.login(authDto.getEmail(),authDto.getPassword());
        return ResponseEntity.status(HttpStatus.OK).body(buildAuthRespone(user, "Đăng nhập thành công"));

    }

}
