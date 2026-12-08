package com.itmo.lab2.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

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

    private LocalDate creationDate;

    @NotNull(message = "Возраст не может быть null")
    @Min(value = 1, message = "Возраст должен быть больше 0")
    private Integer age;

    private String creatureType; // HOBBIT, ELF, HUMAN, GOLLUM

    private Long creatureLocationId; // ссылка на существующий MagicCity

    @NotNull(message = "Уровень атаки не может быть null")
    @Min(value = 1, message = "Уровень атаки должен быть больше 0")
    private Integer attackLevel;

    @DecimalMin(value = "0.0", inclusive = false, message = "Уровень защиты должен быть больше 0")
    private Float defenseLevel;

    private Long ringId; // ссылка на существующее Ring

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

    public LocalDate getCreationDate() {
        return creationDate;
    }

    public void setCreationDate(LocalDate creationDate) {
        this.creationDate = creationDate;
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

    public Long getCreatureLocationId() {
        return creatureLocationId;
    }

    public void setCreatureLocationId(Long creatureLocationId) {
        this.creatureLocationId = creatureLocationId;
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

    public Long getRingId() {
        return ringId;
    }

    public void setRingId(Long ringId) {
        this.ringId = ringId;
    }
}
