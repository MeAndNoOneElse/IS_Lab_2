package com.itmo.lab2.exception;

/**
 * Исключение конфликта параллельных обновлений (оптимистическая блокировка по версии).
 * Возвращает клиенту HTTP 409 Conflict.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
