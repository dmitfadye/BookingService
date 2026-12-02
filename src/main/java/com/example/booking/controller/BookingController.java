package com.example.booking.controller;

import com.example.booking.dto.BookingRequest;
import com.example.booking.dto.BookingResponse;
import com.example.booking.model.BookingStatus;
import com.example.booking.model.WorkspaceType;
import com.example.booking.service.BookingApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * REST-контроллер бронирований.
 */
@Slf4j
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
@Tag(name = "Бронирования", description = "Создание и жизненный цикл бронирований")
public class BookingController {

    private final BookingApiService bookingApiService;

    /**
     * Возвращает бронирования с фильтрами.
     *
     * @param status        статус или null
     * @param customerEmail e-mail клиента или null
     * @param workspaceType тип пространства или null
     * @param date          дата начала или null
     * @param maxPrice      максимальная стоимость или null
     * @return список бронирований
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @GetMapping
    @Operation(summary = "Список бронирований",
            description = "Возвращает бронирования с комбинируемыми фильтрами "
                    + "по статусу, клиенту, типу пространства, дате и стоимости")
    public List<BookingResponse> findAll(
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) String customerEmail,
            @RequestParam(required = false) WorkspaceType workspaceType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) BigDecimal maxPrice) {
        return bookingApiService.findAll(status, customerEmail, workspaceType, date, maxPrice);
    }

    /**
     * Возвращает бронирование по идентификатору.
     *
     * @param id идентификатор
     * @return бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @GetMapping("/{id}")
    @Operation(summary = "Бронирование по идентификатору")
    public BookingResponse findById(@PathVariable Long id) {
        return bookingApiService.findById(id);
    }

    /**
     * Создаёт бронирование.
     *
     * @param request запрос
     * @return созданное бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @PostMapping
    @Operation(summary = "Создать бронирование",
            description = "Создаёт бронирование в статусе PENDING; проверяет занятость интервала")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request) {
        log.info("POST /api/bookings: создание для клиента={}", request.customerId());
        BookingResponse created = bookingApiService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Обновляет период бронирования.
     *
     * @param id      идентификатор
     * @param request запрос
     * @return обновлённое бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @PutMapping("/{id}")
    @Operation(summary = "Изменить период бронирования",
            description = "Пересчитывает стоимость; клиента и пространство изменять нельзя")
    public BookingResponse update(@PathVariable Long id,
                                  @Valid @RequestBody BookingRequest request) {
        log.info("PUT /api/bookings/{}: изменение периода", id);
        return bookingApiService.update(id, request);
    }

    /**
     * Удаляет бронирование.
     *
     * @param id идентификатор
     * @return пустой ответ
     */
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить бронирование")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("DELETE /api/bookings/{}: удаление", id);
        bookingApiService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Подтверждает бронирование.
     *
     * @param id идентификатор
     * @return обновлённое бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @PostMapping("/{id}/confirm")
    @Operation(summary = "Подтвердить бронирование",
            description = "Допустимо только из статуса PENDING")
    public BookingResponse confirm(@PathVariable Long id) {
        log.info("POST /api/bookings/{}/confirm", id);
        return bookingApiService.confirm(id);
    }

    /**
     * Отменяет бронирование.
     *
     * @param id идентификатор
     * @return обновлённое бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @PostMapping("/{id}/cancel")
    @Operation(summary = "Отменить бронирование",
            description = "Допустимо из статусов PENDING и CONFIRMED")
    public BookingResponse cancel(@PathVariable Long id) {
        log.info("POST /api/bookings/{}/cancel", id);
        return bookingApiService.cancel(id);
    }

    /**
     * Завершает бронирование.
     *
     * @param id идентификатор
     * @return обновлённое бронирование
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    @PostMapping("/{id}/complete")
    @Operation(summary = "Завершить бронирование",
            description = "Допустимо только из статуса CONFIRMED")
    public BookingResponse complete(@PathVariable Long id) {
        log.info("POST /api/bookings/{}/complete", id);
        return bookingApiService.complete(id);
    }
}
