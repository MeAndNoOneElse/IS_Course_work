package ru.itmo.is.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/** Составной ключ {@code pricing} (inventoryid, spotid) — OQ-9, D-08. */
@Embeddable
public class PricingId implements Serializable {

    @Column(name = "inventoryid", nullable = false)
    private Long inventoryId;

    @Column(name = "spotid", nullable = false)
    private Long spotId;

    public PricingId() {
    }

    public PricingId(Long inventoryId, Long spotId) {
        this.inventoryId = inventoryId;
        this.spotId = spotId;
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
    }

    public Long getSpotId() {
        return spotId;
    }

    public void setSpotId(Long spotId) {
        this.spotId = spotId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PricingId that)) {
            return false;
        }
        return Objects.equals(inventoryId, that.inventoryId) && Objects.equals(spotId, that.spotId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(inventoryId, spotId);
    }
}