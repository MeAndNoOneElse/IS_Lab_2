package com.itmo.lab2.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * DTO для одного существа при импорте из JSON-файла.
 * Вложенные объекты (координаты, город, кольцо) задаются в той же записи.
 */
public class ImportCreatureDto {

    @NotNull(message = "Имя не может быть null")
    @NotEmpty(message = "Имя не может быть пустым")
    private String name;

    @NotNull(message = "Координаты не могут быть null")
    private ImportCoordinatesDto coordinates;

    @NotNull(message = "Возраст не может быть null")
    @Min(value = 1, message = "Возраст должен быть больше 0")
    private Integer age;

    private String creatureType; // HOBBIT, ELF, HUMAN, GOLLUM

    private ImportMagicCityDto creatureLocation;

    @NotNull(message = "Уровень атаки не может быть null")
    @Min(value = 1, message = "Уровень атаки должен быть больше 0")
    private Integer attackLevel;

    @DecimalMin(value = "0.0", inclusive = false, message = "Уровень защиты должен быть больше 0")
    private Float defenseLevel;

    private ImportRingDto ring;

    public ImportCreatureDto() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ImportCoordinatesDto getCoordinates() {
        return coordinates;
    }

    public void setCoordinates(ImportCoordinatesDto coordinates) {
        this.coordinates = coordinates;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public String getCreatureType() {
        return creatureType;
    }

    public void setCreatureType(String creatureType) {
        this.creatureType = creatureType;
    }

    public ImportMagicCityDto getCreatureLocation() {
        return creatureLocation;
    }

    public void setCreatureLocation(ImportMagicCityDto creatureLocation) {
        this.creatureLocation = creatureLocation;
    }

    public Integer getAttackLevel() {
        return attackLevel;
    }

    public void setAttackLevel(Integer attackLevel) {
        this.attackLevel = attackLevel;
    }

    public Float getDefenseLevel() {
        return defenseLevel;
    }

    public void setDefenseLevel(Float defenseLevel) {
        this.defenseLevel = defenseLevel;
    }

    public ImportRingDto getRing() {
        return ring;
    }

    public void setRing(ImportRingDto ring) {
        this.ring = ring;
    }
}
