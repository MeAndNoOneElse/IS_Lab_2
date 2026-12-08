package com.itmo.lab2.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Добавляет текущего аутентифицированного пользователя в модель всех шаблонов Thymeleaf,
 * чтобы в меню можно было отображать имя пользователя, роль и кнопку выхода.
 */
@ControllerAdvice
public class MenuControllerAdvice {

    @ModelAttribute("currentUser")
    public UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}
