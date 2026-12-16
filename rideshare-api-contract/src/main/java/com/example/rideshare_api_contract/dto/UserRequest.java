package com.example.rideshare_api_contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
/**
 * DTO для создания или полного обновления пользователя (POST / PUT).
 * Все обязательные поля должны присутствовать.
 */
@Schema(description = "Запрос на создание или полное обновление пользователя")
public record UserRequest(
        @Schema(description = "имя пользователя", example = "Кирилл", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Имя пользователя не может быть пустым или null")
        @Size(max = 100, message = "Имя не может быть длиннее 100 символов")
        String firstName,

        @Schema(description = "фамилия пользователя", example = "Кудряшов", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Фамилия пользователя не может быть пустым или null")
        @Size(max = 100, message = "Фамилия не может быть длиннее 100 символов")
        String lastName,
        @Schema(description = "email пользователя", example = "kirillEmpl@gmial.com",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        @NotBlank(message = "Фамилия пользователя не может быть пустым или null")
        @Size(max = 150, message = "email не может быть длиннее 150 символов")
        String email,

        @Schema(description = "дата рождения пользователя", example = "2005-01-14",
                requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDate birthDate
) {
}
