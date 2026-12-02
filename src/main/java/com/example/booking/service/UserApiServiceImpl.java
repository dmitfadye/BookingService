package com.example.booking.service;

import com.example.booking.dto.CustomerRegistrationRequest;
import com.example.booking.dto.UserRequest;
import com.example.booking.dto.UserResponse;
import com.example.booking.model.*;
import com.example.booking.repository.UserJpaRepository;
import com.example.booking.util.TextUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Реализация каталога пользователей на Spring Data JPA.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserApiServiceImpl implements UserApiService {

    private final UserJpaRepository userJpaRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<UserResponse> findAll(UserRole role, Boolean active) {
        log.debug("Поиск пользователей: role={}, active={}", role, active);
        List<User> users;
        if (active != null) {
            users = userJpaRepository.findByActive(active);
        } else {
            users = userJpaRepository.findAll();
        }
        List<UserResponse> result = users.stream()
                .filter(user -> role == null || user.getRole() == role)
                .map(this::toResponse)
                .toList();
        log.debug("Найдено пользователей после фильтрации: {}", result.size());
        return result;
    }

    @Override
    public UserResponse findById(Long id) {
        UserResponse response = toResponse(getUser(id));
        log.debug("Пользователь #{} найден: {}", id, response.email());
        return response;
    }

    @Override
    @Transactional
    public UserResponse create(UserRequest request) {
        log.info("Создание пользователя: email={}, role={}", request.email(), request.role());
        String email = TextUtils.normalizeEmail(request.email());
        if (userJpaRepository.findByEmailIgnoreCase(email).isPresent()) {
            log.warn("Создание пользователя отклонено: e-mail {} уже занят", email);
            throw new IllegalStateException("Пользователь с e-mail " + email + " уже существует");
        }
        User user = buildUser(null, request, LocalDateTime.now(), true);
        UserResponse response = toResponse(userJpaRepository.save(user));
        log.info("Пользователь #{} создан: email={}, role={}", response.id(), response.email(), response.role());
        return response;
    }

    @Override
    @Transactional
    public UserResponse registerCustomer(CustomerRegistrationRequest request) {
        log.info("Саморегистрация клиента: email={}", request.email());
        String email = TextUtils.normalizeEmail(request.email());
        if (userJpaRepository.findByEmailIgnoreCase(email).isPresent()) {
            log.warn("Саморегистрация отклонена: e-mail {} уже занят", email);
            throw new IllegalStateException("Пользователь с e-mail " + email + " уже существует");
        }
        String passwordHash = passwordEncoder.encode(request.password());
        User user = new CustomerUser(null, request.fullName(), email, passwordHash,
                true, LocalDateTime.now(), request.phone(), request.company());
        UserResponse response = toResponse(userJpaRepository.save(user));
        log.info("Клиент #{} зарегистрирован: email={}", response.id(), response.email());
        return response;
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserRequest request) {
        log.info("Обновление пользователя #{}: email={}", id, request.email());
        User existing = getUser(id);
        if (request.role() != existing.getRole()) {
            log.warn("Обновление пользователя #{} отклонено: попытка сменить роль", id);
            throw new IllegalArgumentException("Нельзя изменить роль пользователя");
        }
        String email = TextUtils.normalizeEmail(request.email());
        userJpaRepository.findByEmailIgnoreCase(email).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                log.warn("Обновление пользователя #{} отклонено: e-mail {} уже занят", id, email);
                throw new IllegalStateException("Пользователь с e-mail " + email + " уже существует");
            }
        });
        User updated = buildUser(id, request, existing.getCreatedAt(), existing.isActive());
        UserResponse response = toResponse(userJpaRepository.save(updated));
        log.info("Пользователь #{} обновлён", id);
        return response;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.info("Удаление пользователя #{}", id);
        userJpaRepository.delete(getUser(id));
        log.info("Пользователь #{} удалён", id);
    }

    private User getUser(Long id) {
        return userJpaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден: " + id));
    }

    private User buildUser(Long id, UserRequest request, LocalDateTime createdAt, boolean active) {
        String passwordHash = passwordEncoder.encode(request.password());
        switch (request.role()) {
            case ADMIN:
                return new AdminUser(id, request.fullName(), request.email(), passwordHash,
                        active, createdAt,
                        requireRoleField(request.position(), "position", request.role()));
            case MANAGER:
                return new ManagerUser(id, request.fullName(), request.email(), passwordHash,
                        active, createdAt,
                        requireRoleField(request.department(), "department", request.role()));
            case CUSTOMER:
                return new CustomerUser(id, request.fullName(), request.email(), passwordHash,
                        active, createdAt,
                        requireRoleField(request.phone(), "phone", request.role()),
                        requireRoleField(request.company(), "company", request.role()));
            default:
                throw new IllegalArgumentException("Неизвестная роль: " + request.role());
        }
    }

    private String requireRoleField(String value, String fieldName, UserRole role) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Поле «" + fieldName + "» обязательно для роли " + role);
        }
        return TextUtils.requireText(value, fieldName);
    }

    private UserResponse toResponse(User user) {
        String position = null;
        String department = null;
        String phone = null;
        String company = null;
        if (user instanceof AdminUser) {
            position = ((AdminUser) user).getPosition();
        } else if (user instanceof ManagerUser) {
            department = ((ManagerUser) user).getDepartment();
        } else if (user instanceof CustomerUser) {
            phone = ((CustomerUser) user).getPhone();
            company = ((CustomerUser) user).getCompany();
        }
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt(),
                position,
                department,
                phone,
                company
        );
    }
}
