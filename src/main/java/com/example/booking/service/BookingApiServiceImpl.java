package com.example.booking.service;

import com.example.booking.dto.BookingRequest;
import com.example.booking.dto.BookingResponse;
import com.example.booking.model.*;
import com.example.booking.repository.BookingJpaRepository;
import com.example.booking.repository.UserJpaRepository;
import com.example.booking.repository.WorkspaceJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Реализация сервиса бронирований на Spring Data JPA.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookingApiServiceImpl implements BookingApiService {

    private final BookingJpaRepository bookingJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final WorkspaceJpaRepository workspaceJpaRepository;
    private final BookingAccessPolicy accessPolicy;

    @Override
    public List<BookingResponse> findAll(BookingStatus status, String customerEmail,
                                         WorkspaceType workspaceType, LocalDate date,
                                         BigDecimal maxPrice) {
        log.debug("Поиск бронирований: status={}, customerEmail={}, type={}, date={}, maxPrice={}",
                status, customerEmail, workspaceType, date, maxPrice);
        List<Booking> candidates;
        if (status != null) {
            candidates = bookingJpaRepository.findByStatus(status);
        } else {
            candidates = bookingJpaRepository.findAll();
        }
        BookingSearchFilter filter = new BookingSearchFilter(
                customerEmail, null, status, workspaceType, date, maxPrice);
        BookingAccessPolicy.Caller caller = accessPolicy.caller();
        List<BookingResponse> result = candidates.stream()
                .filter(filter::matches)
                .filter(booking -> caller.staff() || isOwn(booking, caller))
                .map(this::toResponse)
                .toList();
        log.debug("Найдено бронирований после фильтрации: {}", result.size());
        return result;
    }

    @Override
    public BookingResponse findById(Long id) {
        Booking booking = ownedBooking(id);
        BookingResponse response = toResponse(booking);
        log.debug("Бронирование #{} найдено", id);
        return response;
    }

    @Override
    @Transactional
    public BookingResponse create(BookingRequest request) {
        log.info("Создание бронирования: клиент={}, пространство={}, период={} - {}",
                request.customerId(), request.workspaceId(), request.start(), request.end());
        Long customerId = accessPolicy.resolveCustomerId(request.customerId());
        User customer = getUser(customerId);
        if (!customer.isActive()) {
            log.warn("Создание бронирования отклонено: пользователь #{} деактивирован", customer.getId());
            throw new IllegalStateException("Пользователь #" + customer.getId() + " деактивирован");
        }
        if (!customer.canCreateBookings()) {
            log.warn("Создание бронирования отклонено: пользователь #{} без права бронирования", customer.getId());
            throw new IllegalStateException("Пользователь #" + customer.getId()
                    + " не имеет права создавать бронирования");
        }
        Workspace workspace = getWorkspace(request.workspaceId());
        if (!workspace.isActive()) {
            log.warn("Создание бронирования отклонено: пространство #{} недоступно", workspace.getId());
            throw new IllegalStateException("Пространство #" + workspace.getId() + " недоступно");
        }
        validatePeriod(request.start(), request.end());
        if (hasOverlap(workspace.getId(), request.start(), request.end(), null)) {
            log.warn("Создание бронирования отклонено: пространство #{} занято в интервале", workspace.getId());
            throw new IllegalStateException("Пространство уже занято в выбранный интервал");
        }
        Booking booking = new Booking(null, customer, workspace,
                request.start(), request.end(), LocalDateTime.now());
        BookingResponse response = toResponse(bookingJpaRepository.save(booking));
        log.info("Бронирование #{} создано: клиент={}, пространство={}, цена={}",
                response.id(), response.customerEmail(), response.workspaceName(), response.totalPrice());
        return response;
    }

    @Override
    @Transactional
    public BookingResponse update(Long id, BookingRequest request) {
        log.info("Обновление бронирования #{}", id);
        Booking booking = ownedBooking(id);
        Long customerId = accessPolicy.resolveCustomerId(request.customerId());
        if (!booking.getCustomer().getId().equals(customerId)) {
            log.warn("Обновление бронирования #{} отклонено: попытка сменить клиента", id);
            throw new IllegalArgumentException("Нельзя изменить клиента бронирования");
        }
        if (!booking.getWorkspace().getId().equals(request.workspaceId())) {
            log.warn("Обновление бронирования #{} отклонено: попытка сменить пространство", id);
            throw new IllegalArgumentException("Нельзя изменить пространство бронирования");
        }
        validatePeriod(request.start(), request.end());
        if (hasOverlap(booking.getWorkspace().getId(), request.start(), request.end(), id)) {
            log.warn("Обновление бронирования #{} отклонено: интервал занят", id);
            throw new IllegalStateException("Пространство уже занято в выбранный интервал");
        }
        booking.reschedule(request.start(), request.end());
        BookingResponse response = toResponse(bookingJpaRepository.save(booking));
        log.info("Бронирование #{} обновлено: период={} - {}, цена={}",
                id, response.start(), response.end(), response.totalPrice());
        return response;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.info("Удаление бронирования #{}", id);
        bookingJpaRepository.delete(ownedBooking(id));
        log.info("Бронирование #{} удалено", id);
    }

    @Override
    @Transactional
    public BookingResponse confirm(Long id) {
        log.info("Подтверждение бронирования #{}", id);
        Booking booking = ownedBooking(id);
        booking.confirm();
        BookingResponse response = toResponse(bookingJpaRepository.save(booking));
        log.info("Бронирование #{} подтверждено", id);
        return response;
    }

    @Override
    @Transactional
    public BookingResponse cancel(Long id) {
        log.info("Отмена бронирования #{}", id);
        Booking booking = ownedBooking(id);
        booking.cancel();
        BookingResponse response = toResponse(bookingJpaRepository.save(booking));
        log.info("Бронирование #{} отменено", id);
        return response;
    }

    @Override
    @Transactional
    public BookingResponse complete(Long id) {
        log.info("Завершение бронирования #{}", id);
        Booking booking = ownedBooking(id);
        booking.complete();
        BookingResponse response = toResponse(bookingJpaRepository.save(booking));
        log.info("Бронирование #{} завершено", id);
        return response;
    }

    private Booking getBooking(Long id) {
        return bookingJpaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Бронирование не найдено: " + id));
    }

    private Booking ownedBooking(Long id) {
        Booking booking = getBooking(id);
        accessPolicy.requireOwner(booking.getCustomer().getId(), id);
        return booking;
    }

    private boolean isOwn(Booking booking, BookingAccessPolicy.Caller caller) {
        return caller.userId() != null && caller.userId().equals(booking.getCustomer().getId());
    }

    private User getUser(Long id) {
        return userJpaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден: " + id));
    }

    private Workspace getWorkspace(Long id) {
        return workspaceJpaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пространство не найдено: " + id));
    }

    private void validatePeriod(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Начало и окончание бронирования обязательны");
        }
        if (start.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Нельзя бронировать пространство в прошлом");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Окончание бронирования должно быть позже начала");
        }
    }

    private boolean hasOverlap(Long workspaceId, LocalDateTime start, LocalDateTime end,
                               Long excludedBookingId) {
        List<Booking> candidates = bookingJpaRepository.findByWorkspaceId(workspaceId);
        for (Booking candidate : candidates) {
            if (excludedBookingId != null && candidate.getId().equals(excludedBookingId)) {
                continue;
            }
            if (!candidate.isActive()) {
                continue;
            }
            if (start.isBefore(candidate.getEnd()) && end.isAfter(candidate.getStart())) {
                return true;
            }
        }
        return false;
    }

    private BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getCustomer().getId(),
                booking.getCustomer().getEmail(),
                booking.getWorkspace().getId(),
                booking.getWorkspace().getName(),
                booking.getWorkspace().getType(),
                booking.getStart(),
                booking.getEnd(),
                booking.getCreatedAt(),
                booking.getTotalPrice(),
                booking.getStatus()
        );
    }
}
