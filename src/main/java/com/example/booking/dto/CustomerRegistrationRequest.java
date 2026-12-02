package com.example.booking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Запрос на саморегистрацию клиента (лабораторная работа №4).
 *
 * <p>Роли в запросе нет специально: публичная регистрация всегда создаёт
 * пользователя с ролью CUSTOMER, поэтому повысить права через этот
 * endpoint невозможно. Пользователей с ролями ADMIN и MANAGER создаёт
 * только администратор через {@code POST /api/users}.</p>
 *
 * @param fullName ФИО
 * @param email    e-mail
 * @param password пароль в открытом виде (хешируется на сервере)
 * @param phone    телефон
 * @param company  компания
 */
@Schema(description = "Запрос на саморегистрацию клиента (всегда роль CUSTOMER)")
public record CustomerRegistrationRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String password,
        @NotBlank String phone,
        @NotBlank String company
) {
}
