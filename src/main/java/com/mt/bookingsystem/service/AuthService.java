package com.mt.bookingsystem.service;

import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(String email, String password, String fullName) {
        if(email == null || email.trim().isEmpty()) throw new IllegalStateException("Email không được để trống");
        if(password == null || password.trim().isEmpty())  throw new IllegalStateException("Mật khẩu không được để trống");
        if(fullName == null || fullName.trim().isEmpty()) throw new IllegalStateException("họ và tên không được để trống");
        if(userRepository.existsByEmail(email)) throw new IllegalStateException("email đã tồn tại");
        //nếu hợp lệ
        User user = new User();
        user.setEmail(email.trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(password.trim()));
        user.setFullName(fullName.trim());
        user.setRole(User.Role.CUSTOMER); //mặc định là khách hàng
        user.setCreateAt(LocalDateTime.now());
        userRepository.save(user);
        return user;
    }

}
