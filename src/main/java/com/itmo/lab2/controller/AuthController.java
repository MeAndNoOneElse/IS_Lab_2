package com.itmo.lab2.controller;

import com.itmo.lab2.dto.AuthRequest;
import com.itmo.lab2.dto.AuthResponse;
import com.itmo.lab2.dto.RegisterRequest;
import com.itmo.lab2.entity.User;
import com.itmo.lab2.repository.UserRepository;
import com.itmo.lab2.security.JwtUtil;
import com.itmo.lab2.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Optional;

/**
 * Контроллер аутентификации и регистрации.
 * API-методы возвращают JSON, веб-формы — перенаправления.
 */
@Controller
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<?> login(@Valid @RequestBody AuthRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        Optional<User> userOpt = userRepository.findByUsername(request.getUsername());
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body("Пользователь не найден");
        }
        User user = userOpt.get();
        String jwt = jwtUtil.generateToken(new UserPrincipal(user));

        return ResponseEntity.ok(new AuthResponse(jwt, user.getUsername(), user.getRole().name()));
    }

    @PostMapping("/register")
    public RedirectView register(@Valid @ModelAttribute RegisterRequest request,
                                 RedirectAttributes redirectAttributes) {
        if (userRepository.existsByUsername(request.getUsername())) {
            redirectAttributes.addFlashAttribute("error", "Пользователь с таким именем уже существует");
            return new RedirectView("/register");
        }

        User user = new User(
                request.getUsername(),
                passwordEncoder.encode(request.getPassword()),
                User.Role.USER
        );
        userRepository.save(user);

        redirectAttributes.addFlashAttribute("success", "Регистрация успешна. Теперь вы можете войти.");
        String loginUrl = UriComponentsBuilder.fromPath("/login")
                .queryParam("success", "true")
                .build()
                .toUriString();
        return new RedirectView(loginUrl);
    }
}
