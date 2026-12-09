package ru.itmo.is.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/** Составной ключ {@code instock} (spotid, inventoryid). */
@Embeddable
public class InStockId implements Serializable {

    @Column(name = "spotid", nullable = false)
    private Long spotId;

    @Column(name = "inventoryid", nullable = false)
    private Long inventoryId;

    public InStockId() {
    }

    public InStockId(Long spotId, Long inventoryId) {
        this.spotId = spotId;
        this.inventoryId = inventoryId;
    }

    public Long getSpotId() {
        return spotId;
    }

    public void setSpotId(Long spotId) {
        this.spotId = spotId;
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof InStockId that)) {
            return false;
        }
        return Objects.equals(spotId, that.spotId) && Objects.equals(inventoryId, that.inventoryId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(spotId, inventoryId);
    }
}