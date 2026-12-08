package com.itmo.lab2.config;

import com.itmo.lab2.entity.User;
import com.itmo.lab2.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Создаёт администратора admin/admin при первом запуске, если его ещё нет.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        Optional<User> admin = userRepository.findByUsername("admin");
        if (admin.isEmpty()) {
            User user = new User("admin", passwordEncoder.encode("admin"), User.Role.ADMIN);
            userRepository.save(user);
            System.out.println("Создан администратор: admin / admin");
        } else {
            // Обновим пароль и роль на случай, если запись была создана вручную без правильного хеша
            User user = admin.get();
            user.setPassword(passwordEncoder.encode("admin"));
            user.setRole(User.Role.ADMIN);
            userRepository.save(user);
        }
    }
}
