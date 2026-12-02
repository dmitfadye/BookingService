package com.example.booking.controller;

import com.example.booking.dto.CustomerRegistrationRequest;
import com.example.booking.dto.UserRequest;
import com.example.booking.dto.UserResponse;
import com.example.booking.model.UserRole;
import com.example.booking.service.UserApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST-контроллер каталога пользователей.
 */
@Slf4j
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Пользователи", description = "Регистрация и управление пользователями")
public class UserController {

    private final UserApiService userApiService;

    /**
     * Возвращает пользователей с фильтрами.
     *
     * @param role   роль или null
     * @param active признак активности или null
     * @return список пользователей
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    @Operation(summary = "Список пользователей",
            description = "Возвращает пользователей с необязательными фильтрами по роли и активности")
    public List<UserResponse> findAll(@RequestParam(required = false) UserRole role,
                                      @RequestParam(required = false) Boolean active) {
        return userApiService.findAll(role, active);
    }

    /**
     * Возвращает пользователя по идентификатору.
     *
     * @param id идентификатор
     * @return пользователь
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    @Operation(summary = "Пользователь по идентификатору")
    public UserResponse findById(@PathVariable Long id) {
        return userApiService.findById(id);
    }

    /**
     * Создаёт пользователя с указанной ролью (только администратор).
     *
     * @param request запрос
     * @return созданный пользователь
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @Operation(summary = "Создать пользователя",
            description = "Только ADMIN. Создаёт пользователя с указанной ролью; пароль хешируется на сервере")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        log.info("POST /api/users: создание email={} role={}", request.email(), request.role());
        UserResponse created = userApiService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Регистрирует клиента через публичную саморегистрацию.
     *
     * <p>Роли в запросе нет: всегда создаётся CUSTOMER, повысить права
     * через этот endpoint невозможно.</p>
     *
     * @param request запрос на регистрацию
     * @return созданный клиент
     */
    @PreAuthorize("permitAll()")
    @PostMapping("/register")
    @Operation(summary = "Зарегистрировать клиента",
            description = "Открытая саморегистрация; всегда создаёт роль CUSTOMER")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody CustomerRegistrationRequest request) {
        log.info("POST /api/users/register: саморегистрация email={}", request.email());
        UserResponse created = userApiService.registerCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Обновляет пользователя.
     *
     * @param id      идентификатор
     * @param request запрос
     * @return обновлённый пользователь
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @Operation(summary = "Обновить пользователя",
            description = "Обновляет данные пользователя; роль изменять нельзя")
    public UserResponse update(@PathVariable Long id,
                               @Valid @RequestBody UserRequest request) {
        log.info("PUT /api/users/{}: обновление", id);
        return userApiService.update(id, request);
    }

    /**
     * Удаляет пользователя.
     *
     * @param id идентификатор
     * @return пустой ответ
     */
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить пользователя")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("DELETE /api/users/{}: удаление", id);
        userApiService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
