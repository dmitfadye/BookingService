package com.example.booking.service;

import com.example.booking.model.User;
import com.example.booking.repository.UserJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Привязка текущего principal к записи пользователя базы данных (лабораторная работа №4).
 *
 * <p>Ролевая матрица отвечает «можно ли сюда вообще», эта политика — «можно ли именно это»:
 * CUSTOMER работает только со своими бронированиями, MANAGER и ADMIN — со всеми.
 * In-memory демо-пользователи staff-ролей (без записи в базе) считаются персоналом.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingAccessPolicy {

    private final UserJpaRepository userJpaRepository;

    /**
     * Снимок вызывающего: персонал ли и id записи в базе (null — записи нет).
     *
     * @return вызывающий
     */
    public Caller caller() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean staff = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                        || authority.getAuthority().equals("ROLE_MANAGER"));
        Long userId = null;
        String username = authentication != null ? authentication.getName() : null;
        if (username != null) {
            userId = userJpaRepository.findByEmailIgnoreCase(username).map(User::getId).orElse(null);
        }
        return new Caller(staff, username, userId);
    }

    /**
     * Проверяет, что бронирование принадлежит вызывающему (персонал — всегда можно).
     *
     * @param customerId владелец бронирования
     * @param bookingId id для лога
     */
    public void requireOwner(Long customerId, Long bookingId) {
        Caller caller = caller();
        if (!caller.staff()
                && (caller.userId() == null || !caller.userId().equals(customerId))) {
            log.warn("Отказ: '{}' чужое бронирование #{}", caller.username(), bookingId);
            throw new AccessDeniedException("Чужое бронирование: недостаточно прав");
        }
    }

    /**
     * Определяет, от чьего имени создавать бронирование: персонал — как в запросе,
     * клиент — строго от своего id (поле запроса игнорируется).
     *
     * @param requestedId customerId из запроса
     * @return подтверждённый id клиента
     */
    public Long resolveCustomerId(Long requestedId) {
        Caller caller = caller();
        if (caller.staff()) {
            return requestedId;
        }
        if (caller.userId() == null) {
            log.warn("Отказ: '{}' без записи в базе создаёт бронирование", caller.username());
            throw new AccessDeniedException("Нет привязки учётной записи к клиенту");
        }
        if (!caller.userId().equals(requestedId)) {
            log.warn("Подмена customerId: '{}' запросил {}, использован свой {}",
                    caller.username(), requestedId, caller.userId());
        }
        return caller.userId();
    }

    /**
     * Вызывающий: персонал ли, его логин и id в базе.
     *
     * @param staff персонал (ADMIN/MANAGER)
     * @param username логин principal
     * @param userId id в базе или null
     */
    public record Caller(boolean staff, String username, Long userId) {
    }
}
