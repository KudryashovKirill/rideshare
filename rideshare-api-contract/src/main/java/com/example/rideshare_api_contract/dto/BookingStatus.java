package com.example.rideshare_api_contract.dto;
/**
 * Статус для бронирования(В ОЖИДАНИИ ПОДТВЕРЖЕНИЯ, ПОДТВЕРЖДЕНА, В БРОНИРОВАНИИ ОТКАЗАНО)
 */
public enum BookingStatus {
    PENDING(1), CONFIRMED(2), REJECTED(3);

    private final int value;

    BookingStatus(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}

