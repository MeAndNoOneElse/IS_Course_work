package ru.itmo.is.inventory.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Размещение инвентаря на точке (таблица {@code instock}). */
@Entity
@Table(name = "instock")
public class InStock {

    @EmbeddedId
    private InStockId id;

    public InStock() {
    }

    public InStockId getId() {
        return id;
    }

    public void setId(InStockId id) {
        this.id = id;
    }
}