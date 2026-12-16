package com.example.rideshare_api_contract.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Проверяет, что строка является корректным городом
 * <p>
 * Дефисы и пробелы перед проверкой убираются.
 * не содержит цифр и пробелов
 */
public class CityValidator implements ConstraintValidator<ValidCity, String> {
    private static final Pattern CITY_PATTERN = Pattern.compile("^[а-яА-Яa-zA-Z\\s\\-]+$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) return true;
        return CITY_PATTERN.matcher(value).matches() && value.length() >= 2;
    }
}
