package com.itmo.lab2.exception;

import java.util.HashMap;
import java.util.Map;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Глобальный обработчик исключений для AJAX-запросов.
 * Возвращает JSON вида {@code {success: false, message: "..."}} вместо HTML-страницы ошибки.
 */
@RestControllerAdvice
public class AjaxExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> handleNotFound(EntityNotFoundException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", ex.getMessage());
        return result;
    }

    @ExceptionHandler(ReferencedEntityException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> handleReferenced(ReferencedEntityException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", ex.getMessage());
        return result;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> handleDataIntegrity(DataIntegrityViolationException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", "Нарушение целостности данных: " + ex.getMostSpecificCause().getMessage());
        return result;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", "Ошибка валидации данных: " + ex.getMessage());
        return result;
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> handleConflict(ConflictException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", ex.getMessage());
        return result;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("message", "Некорректный тип параметра: " + ex.getName());
        return result;
    }

    /**
     * Общие Exception-хэндлеры для AJAX. Статус задаётся явно в ResponseEntity:
     * 409 Conflict для конфликтов конкурентного доступа (ошибка сериализации/версий),
     * 500 — для остальных. @ResponseStatus на методе здесь нельзя: он перебил бы
     * явно выставленный 409.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        if (ConcurrencyFailures.isConflict(ex)) {
            result.put("message",
                    "Данные изменены конкурирующей операцией. Обновите страницу и повторите действие.");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
        }
        result.put("message", "Внутренняя ошибка: " + ex.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(result);
    }
}
