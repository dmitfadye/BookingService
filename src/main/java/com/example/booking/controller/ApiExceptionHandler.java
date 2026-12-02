package com.example.booking.controller;

import com.example.booking.service.ResourceNotFoundException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Преобразует исключения сервисного слоя в HTTP-ответы.
 */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Обрабатывает отсутствие ресурса.
     *
     * @param exception исключение
     * @return ответ 404
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException exception) {
        log.warn("Ресурс не найден: {}", exception.getMessage());
        return response(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    /**
     * Обрабатывает конфликты данных.
     *
     * @param exception исключение
     * @return ответ 409
     */
    @ExceptionHandler({IllegalStateException.class, DataIntegrityViolationException.class})
    public ResponseEntity<ApiError> handleConflict(RuntimeException exception) {
        log.warn("Конфликт данных: {}", exception.getMessage());
        return response(HttpStatus.CONFLICT, exception.getMessage());
    }

    /**
     * Обрабатывает ошибки валидации тела запроса.
     *
     * @param exception исключение
     * @return ответ 400
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("Ошибка валидации: {}", message);
        return response(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Обрабатывает нарушения ограничений валидации.
     *
     * @param exception исключение
     * @return ответ 400
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException exception) {
        log.warn("Нарушение ограничений: {}", exception.getMessage());
        return response(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    /**
     * Обрабатывает некорректные аргументы.
     *
     * @param exception исключение
     * @return ответ 400
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleBadRequest(IllegalArgumentException exception) {
        log.warn("Некорректный запрос: {}", exception.getMessage());
        return response(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    /**
     * Обрабатывает отказ в доступе по ролям.
     *
     * @param exception исключение
     * @return ответ 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception) {
        log.warn("Доступ запрещён: {}", exception.getMessage());
        return response(HttpStatus.FORBIDDEN, "Доступ запрещён: недостаточно прав");
    }

    /**
     * Обрабатывает ошибки аутентификации.
     *
     * @param exception исключение
     * @return ответ 401
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException exception) {
        log.warn("Ошибка аутентификации: {}", exception.getMessage());
        return response(HttpStatus.UNAUTHORIZED, "Требуется аутентификация");
    }

    /**
     * Обрабатывает битое тело запроса (невалидный JSON).
     *
     * @param exception исключение
     * @return ответ 400
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableMessage(HttpMessageNotReadableException exception) {
        log.warn("Нечитаемое тело запроса: {}", exception.getMessage());
        return response(HttpStatus.BAD_REQUEST, "Некорректное тело запроса: ожидается валидный JSON");
    }

    /**
     * Обрабатывает ошибки конвертации параметров (например, ?role=UNKNOWN).
     *
     * @param exception исключение
     * @return ответ 400
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        log.warn("Некорректный параметр запроса {}: {}", exception.getName(), exception.getValue());
        return response(HttpStatus.BAD_REQUEST,
                "Некорректное значение параметра '" + exception.getName() + "'");
    }

    /**
     * Обрабатывает обращение к несуществующему пути.
     *
     * @param exception исключение
     * @return ответ 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException exception) {
        log.warn("Несуществующий путь: {}", exception.getResourcePath());
        return response(HttpStatus.NOT_FOUND, "Путь не найден: " + exception.getResourcePath());
    }

    /**
     * Ловит всё необработанное, чтобы 500-е тоже попадали в лог.
     *
     * @param exception исключение
     * @return ответ 500
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception) {
        log.error("Необработанная ошибка", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера");
    }

    private ResponseEntity<ApiError> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), message));
    }
}
