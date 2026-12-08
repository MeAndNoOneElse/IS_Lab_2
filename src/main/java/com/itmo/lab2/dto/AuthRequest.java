package com.itmo.lab2.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Запрос на вход в систему.
 */
public class AuthRequest {

    @NotNull
    @NotEmpty(message = "Имя пользователя не может быть пустым")
    private String username;

    @NotNull
    @NotEmpty(message = "Пароль не может быть пустым")
    private String password;

    public AuthRequest() {
    }

    public AuthRequest(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
