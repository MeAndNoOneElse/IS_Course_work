package ru.itmo.is.analytics.repository;

/** Native projection for 28-day rent history by type/size/spot/ISODOW (PLAYBOOK §19.6.1). */
public interface DemandHistoryRow {

    Long getTypeId();

    Float getSize();

    Long getSpotId();

    Integer getIsoDow();

    Long getRents();
}