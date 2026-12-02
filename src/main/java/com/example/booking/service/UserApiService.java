package com.example.booking.service;

import com.example.booking.dto.CustomerRegistrationRequest;
import com.example.booking.dto.UserRequest;
import com.example.booking.dto.UserResponse;
import com.example.booking.model.UserRole;

import java.util.List;

/**
 * Сервис каталога пользователей на Spring Data JPA (лабораторная работа №2).
 */
public interface UserApiService {

    /**
     * Возвращает пользователей с фильтрами.
     *
     * @param role   роль или null
     * @param active признак активности или null
     * @return список пользователей
     */
    List<UserResponse> findAll(UserRole role, Boolean active);

    /**
     * Возвращает пользователя по идентификатору.
     *
     * @param id идентификатор
     * @return пользователь
     */
    UserResponse findById(Long id);

    /**
     * Создаёт пользователя с указанной ролью.
     *
     * <p>Вызывается только администратором (см. матрицу доступа в SecurityConfig):
     * роль из запроса применяется как есть.</p>
     *
     * @param request запрос
     * @return созданный пользователь
     */
    UserResponse create(UserRequest request);

    /**
     * Регистрирует клиента через публичную саморегистрацию.
     *
     * <p>Всегда создаёт пользователя с ролью CUSTOMER: роли в запросе нет,
     * повысить права через этот метод невозможно.</p>
     *
     * @param request запрос на регистрацию
     * @return созданный пользователь
     */
    UserResponse registerCustomer(CustomerRegistrationRequest request);

    /**
     * Обновляет пользователя.
     *
     * @param id      идентификатор
     * @param request запрос
     * @return обновлённый пользователь
     */
    UserResponse update(Long id, UserRequest request);

    /**
     * Удаляет пользователя.
     *
     * @param id идентификатор
     */
    void delete(Long id);
}
