package com.itmo.lab2.exception;

/**
 * Исключение ошибки валидации бизнес-правил (проверяется на программном уровне,
 * не отображается в ограничениях БД).
 */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
