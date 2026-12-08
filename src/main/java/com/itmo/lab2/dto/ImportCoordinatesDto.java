package com.itmo.lab2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Координаты для импорта. X и Y должны быть положительными.
 */
public class ImportCoordinatesDto {

    @NotNull(message = "X не может быть null")
    @Min(value = 1, message = "Координата X должна быть больше 0")
    private Long x;

    @NotNull(message = "Y не может быть null")
    @Min(value = 1, message = "Координата Y должна быть больше 0")
    private Long y;

    public ImportCoordinatesDto() {
    }

    public Long getX() {
        return x;
    }

    public void setX(Long x) {
        this.x = x;
    }

    public Long getY() {
        return y;
    }

    public void setY(Long y) {
        this.y = y;
    }
}
