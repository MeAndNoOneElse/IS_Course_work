package ru.itmo.is.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Demand forecast row (PLAYBOOK §14.10). */
@Entity
@Table(name = "demandforecast")
public class DemandForecast {

    @EmbeddedId
    private DemandForecastId id;

    @Column(name = "amount")
    private Integer amount;

    public DemandForecastId getId() {
        return id;
    }

    public void setId(DemandForecastId id) {
        this.id = id;
    }

    public Integer getAmount() {
        return amount;
    }

    public void setAmount(Integer amount) {
        this.amount = amount;
    }
}