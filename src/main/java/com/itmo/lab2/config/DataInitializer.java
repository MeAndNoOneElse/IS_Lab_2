package com.itmo.lab2.config;

import com.itmo.lab2.entity.User;
import com.itmo.lab2.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Создаёт администратора только при отсутствии записи; существующие данные не меняет.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.username:admin}")
    private String username;

    @Value("${app.bootstrap.password:admin}")
    private String password;

    @Value("${app.bootstrap.require-strong-password:false}")
    private boolean requireStrongPassword;

    @Override
    public void run(String... args) throws Exception {
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("Bootstrap administrator username must not be blank");
        }
        if (requireStrongPassword && (password == null || password.length() < 16
                || password.equalsIgnoreCase(username) || password.equalsIgnoreCase("admin"))) {
            throw new IllegalStateException("Bootstrap administrator requires a strong password (at least 16 characters)");
        }
        Optional<User> admin = userRepository.findByUsername(username);
        if (admin.isEmpty()) {
            User user = new User(username, passwordEncoder.encode(password), User.Role.ADMIN);
            userRepository.save(user);
        }
    }
}
