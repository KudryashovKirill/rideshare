package com.example.rideshare_api_contract.dto;

/**
 * Статус для поездки(АКТИВНА, ВСЕ МЕСТА ЗАБРОНИРОВАНЫ, ПОЕЗДКА ОТМЕНЕНА, ПОЕЗДКА ЗАВЕРШЕНА)
 */
public enum RideStatus {
    ACTIVE(1), FULL(2), CANCELED(3), COMPLETED(4);
    private final int value;

    RideStatus(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}
