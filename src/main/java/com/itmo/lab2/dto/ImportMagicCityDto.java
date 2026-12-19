package com.itmo.lab2.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.itmo.lab2.entity.BookCreatureType;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/** Поля, реально переданные в JSON, отличимы от отсутствующих, включая явный null. */
public class ImportMagicCityDto {
    private String name;
    private Float area;
    private Long population;
    private LocalDate establishmentDate;
    private BookCreatureType governor;
    private Boolean capital;
    private Double populationDensity;
    private final Set<String> present = new HashSet<>();

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Float getArea() { return area; }
    @JsonSetter
    public void setArea(Float area) { this.area = area; present.add("area"); }
    public Long getPopulation() { return population; }
    @JsonSetter
    public void setPopulation(Long population) { this.population = population; present.add("population"); }
    public LocalDate getEstablishmentDate() { return establishmentDate; }
    @JsonSetter
    public void setEstablishmentDate(LocalDate date) { this.establishmentDate = date; present.add("establishmentDate"); }
    public BookCreatureType getGovernor() { return governor; }
    @JsonSetter
    public void setGovernor(BookCreatureType governor) { this.governor = governor; present.add("governor"); }
    public Boolean getCapital() { return capital; }
    @JsonSetter
    public void setCapital(Boolean capital) { this.capital = capital; present.add("capital"); }
    public Double getPopulationDensity() { return populationDensity; }
    @JsonSetter
    public void setPopulationDensity(Double density) { this.populationDensity = density; present.add("populationDensity"); }
    public boolean has(String field) { return present.contains(field); }
}
