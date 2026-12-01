package com.example.booking.controller;

import com.example.booking.dto.WorkspaceRequest;
import com.example.booking.dto.WorkspaceResponse;
import com.example.booking.model.WorkspaceType;
import com.example.booking.service.WorkspaceApiService;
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
 * REST-контроллер каталога рабочих пространств.
 */
@Slf4j
@RestController
@RequestMapping("/api/workspaces")
@RequiredArgsConstructor
@Tag(name = "Рабочие пространства",
        description = "Переговорные комнаты и коворкинг-места")
public class WorkspaceController {

    private final WorkspaceApiService workspaceApiService;

    /**
     * Возвращает пространства с фильтрами.
     *
     * @param type   тип или null
     * @param active признак доступности или null
     * @return список пространств
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @GetMapping
    @Operation(summary = "Список рабочих пространств",
            description = "Возвращает пространства с необязательными фильтрами по типу и доступности")
    public List<WorkspaceResponse> findAll(@RequestParam(required = false) WorkspaceType type,
                                           @RequestParam(required = false) Boolean active) {
        return workspaceApiService.findAll(type, active);
    }

    /**
     * Возвращает пространство по идентификатору.
     *
     * @param id идентификатор
     * @return пространство
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @GetMapping("/{id}")
    @Operation(summary = "Рабочее пространство по идентификатору")
    public WorkspaceResponse findById(@PathVariable Long id) {
        return workspaceApiService.findById(id);
    }

    /**
     * Создаёт пространство.
     *
     * @param request запрос
     * @return созданное пространство
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping
    @Operation(summary = "Создать рабочее пространство",
            description = "Создаёт переговорную комнату или коворкинг-место")
    public ResponseEntity<WorkspaceResponse> create(@Valid @RequestBody WorkspaceRequest request) {
        log.info("POST /api/workspaces: создание name={}", request.name());
        WorkspaceResponse created = workspaceApiService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Обновляет пространство.
     *
     * @param id      идентификатор
     * @param request запрос
     * @return обновлённое пространство
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PutMapping("/{id}")
    @Operation(summary = "Обновить рабочее пространство",
            description = "Обновляет параметры пространства; тип изменять нельзя")
    public WorkspaceResponse update(@PathVariable Long id,
                                    @Valid @RequestBody WorkspaceRequest request) {
        log.info("PUT /api/workspaces/{}: обновление", id);
        return workspaceApiService.update(id, request);
    }

    /**
     * Удаляет пространство.
     *
     * @param id идентификатор
     * @return пустой ответ
     */
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить рабочее пространство")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("DELETE /api/workspaces/{}: удаление", id);
        workspaceApiService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
