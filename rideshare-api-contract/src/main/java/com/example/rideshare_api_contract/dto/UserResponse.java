package com.example.rideshare_api_contract.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Данные пользователя в ответе API.
 *
 * Расширяет RepresentationModel для поддержки HATEOAS-ссылок — поэтому здесь
 * обычный класс с Lombok, а не record.
 * Поля со значением null не попадают в JSON ответа.
 */
@Getter
@Builder
@EqualsAndHashCode(callSuper = false)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Relation(collectionRelation = "users", itemRelation = "user")
@Schema(description = "Информация о пользователе")
public class UserResponse extends RepresentationModel<UserResponse> {
    @Schema(description = "Уникальный идентификатор пользователя", example = "1")
    private final UUID id;

    @Schema(description = "Имя пользователя", example = "Кирилл")
    private final String firstName;

    @Schema(description = "Фамилия пользователя", example = "Кудряшов")
    private final String lastName;

    @Schema(description = "Полное имя (firstName + lastName)", example = "Кирилл Кудряшов")
    private final String fullName;

    @Schema(description = "Email пользователя", example = "user231@example.com")
    private final String email;

    @Schema(description = "Дата рождения пользователя", example = "2005-09-09")
    private final LocalDate birthDate;
}
