package com.itmo.lab2.dto;

import com.fasterxml.jackson.annotation.JsonSetter;

/** Частичное обновление кольца: отсутствие power сохраняет значение, null очищает его. */
public class ImportRingDto {
    private String name;
    private Long power;
    private boolean powerPresent;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getPower() { return power; }
    @JsonSetter
    public void setPower(Long power) {
        this.power = power;
        this.powerPresent = true;
    }
    public boolean hasPower() { return powerPresent; }
}
