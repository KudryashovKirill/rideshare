package com.example.rideshare_api_contract.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Аннотация для валидации города.
 *
 * цифры в названии горорда не допустимы — они игнорируются при проверке.
 * null и пустая строка считаются корректными: за обязательность отвечает @NotBlank.
 *
 * Примеры валидных значений:
 *   Moscow
 */
@Documented
@Constraint(validatedBy = CityValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidCity {

    String message() default "Некорректный город. Допустимы форматы без цифр и спец знаков";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
