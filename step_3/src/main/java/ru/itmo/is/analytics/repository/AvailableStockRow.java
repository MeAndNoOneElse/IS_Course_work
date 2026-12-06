package ru.itmo.is.analytics.repository;

/** Available stock per type/size/spot (PLAYBOOK §14.9). */
public interface AvailableStockRow {

    Long getTypeId();

    Float getSize();

    Long getSpotId();

    long getAvailable();
}