package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
/**
 * Запрос для частичного обновления пользователя (PATCH, семантика JSON Merge Patch).
 *
 * Все поля необязательны. Передайте только то, что нужно изменить.
 * Поля, которые не переданы (null), сервис оставляет без изменений.
 */
@Schema(description = "Частичное обновление пользователя. Передайте только те поля, которые нужно изменить.")
public record PatchUserRequest(
        @Schema(description = "имя пользователя", example = "Кирилл")
        @Size(max = 100, message = "Имя не может быть длиннее 100 символов")
        String firstName,

        @Schema(description = "фамилия пользователя", example = "Кудряшов")
        @Size(max = 100, message = "Фамилия не может быть длиннее 100 символов")
        String lastName,

        @Schema(description = "дата рождения пользователя", example = "2005-01-14")
        LocalDate birthDate,

        @Schema(description = "email пользователя", example = "kirillEmpl@gmial.com")
        @Size(max = 150, message = "email не может быть длиннее 150 символов")
        String email
) {}
