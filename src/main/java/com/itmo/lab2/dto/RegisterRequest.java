package com.itmo.lab2.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Запрос на регистрацию нового пользователя.
 */
public class RegisterRequest {

    @NotNull
    @NotEmpty(message = "Имя пользователя не может быть пустым")
    private String username;

    @NotNull
    @NotEmpty(message = "Пароль не может быть пустым")
    private String password;

    public RegisterRequest() {
    }

    public RegisterRequest(String username, String password) {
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
