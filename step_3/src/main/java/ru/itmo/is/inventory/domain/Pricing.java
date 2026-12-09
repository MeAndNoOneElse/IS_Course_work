package ru.itmo.is.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Тариф точки для предмета (таблица {@code pricing}). */
@Entity
@Table(name = "pricing")
public class Pricing {

    @EmbeddedId
    private PricingId id;

    @Column(name = "price")
    private Float price;

    public Pricing() {
    }

    public PricingId getId() {
        return id;
    }

    public void setId(PricingId id) {
        this.id = id;
    }

    public Float getPrice() {
        return price;
    }

    public void setPrice(Float price) {
        this.price = price;
    }
}