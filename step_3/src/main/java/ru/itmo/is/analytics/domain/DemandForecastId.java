package ru.itmo.is.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** Composite key of {@code demandforecast} (PLAYBOOK §14.10). */
@Embeddable
public class DemandForecastId implements Serializable {

    @Column(name = "inventorytype", nullable = false)
    private Long inventoryTypeId;

    @Column(name = "spotid", nullable = false)
    private Long spotId;

    @Column(name = "size", nullable = false)
    private Float size;

    @Column(name = "forecastdate", nullable = false)
    private LocalDate forecastDate;

    public DemandForecastId() {
    }

    public DemandForecastId(Long inventoryTypeId, Long spotId, Float size, LocalDate forecastDate) {
        this.inventoryTypeId = inventoryTypeId;
        this.spotId = spotId;
        this.size = size;
        this.forecastDate = forecastDate;
    }

    public Long getInventoryTypeId() {
        return inventoryTypeId;
    }

    public void setInventoryTypeId(Long inventoryTypeId) {
        this.inventoryTypeId = inventoryTypeId;
    }

    public Long getSpotId() {
        return spotId;
    }

    public void setSpotId(Long spotId) {
        this.spotId = spotId;
    }

    public Float getSize() {
        return size;
    }

    public void setSize(Float size) {
        this.size = size;
    }

    public LocalDate getForecastDate() {
        return forecastDate;
    }

    public void setForecastDate(LocalDate forecastDate) {
        this.forecastDate = forecastDate;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DemandForecastId that)) {
            return false;
        }
        return Objects.equals(inventoryTypeId, that.inventoryTypeId)
                && Objects.equals(spotId, that.spotId)
                && Objects.equals(size, that.size)
                && Objects.equals(forecastDate, that.forecastDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(inventoryTypeId, spotId, size, forecastDate);
    }
}