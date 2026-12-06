package ru.itmo.is.analytics.repository;

/** Aggregated demand per type/size/spot (PLAYBOOK §14.9). */
public interface ForecastAggregateRow {

    Long getTypeId();

    Float getSize();

    Long getSpotId();

    Long getAmount();
}