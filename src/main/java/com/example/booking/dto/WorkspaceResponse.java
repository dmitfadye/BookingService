package com.example.booking.dto;

import com.example.booking.model.WorkspaceType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Ответ с данными рабочего пространства.
 *
 * @param id              идентификатор
 * @param name            название
 * @param location        расположение
 * @param capacity        вместимость
 * @param pricePerHour    цена за час
 * @param type            тип пространства
 * @param active          признак доступности
 * @param projector       наличие проектора
 * @param videoConference наличие видеосвязи
 * @param monitorIncluded наличие монитора
 * @param nearWindow      расположение у окна
 */
@Schema(description = "Ответ с данными рабочего пространства")
public record WorkspaceResponse(
        Long id,
        String name,
        String location,
        int capacity,
        BigDecimal pricePerHour,
        WorkspaceType type,
        boolean active,
        Boolean projector,
        Boolean videoConference,
        Boolean monitorIncluded,
        Boolean nearWindow
) {
}
