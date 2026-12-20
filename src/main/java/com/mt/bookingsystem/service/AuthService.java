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
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName);
        user.setRole(User.Role.CUSTOMER); //mặc định là khách hàng
        user.setCreateAt(LocalDateTime.now());
        userRepository.save(user);
        return user;
    }

    @Transactional
    public User login(String email, String password) {
        if(email == null || email.trim().isEmpty()) throw new IllegalStateException("Email không được để trống");
        if(password == null || password.trim().isEmpty()) throw new IllegalStateException("Mật khẩu không được để trống");
        User user = userRepository.findByEmail(email).orElseThrow(() ->  new IllegalStateException("Email không tồn tại"));
        if(!passwordEncoder.matches(password,user.getPasswordHash())) throw new IllegalStateException("Mật khẩu không chính xác");
        return user;
    }
}
