package com.example.booking.controller;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Тело ответа об ошибке REST API.
 *
 * @param timestamp время ошибки
 * @param message   описание ошибки
 */
@Schema(description = "Тело ответа об ошибке REST API")
public record ApiError(Instant timestamp, String message) {
}
