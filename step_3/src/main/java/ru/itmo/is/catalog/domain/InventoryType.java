package ru.itmo.is.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;
import ru.itmo.is.common.persistence.DurationIntervalUserType;

import java.time.Duration;

/** Тип инвентаря (таблица {@code inventorytype}). */
@Entity
@Table(name = "inventorytype")
public class InventoryType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Type(DurationIntervalUserType.class)
    @Column(name = "durability", columnDefinition = "interval")
    private Duration durability;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Duration getDurability() {
        return durability;
    }

    public void setDurability(Duration durability) {
        this.durability = durability;
    }
}