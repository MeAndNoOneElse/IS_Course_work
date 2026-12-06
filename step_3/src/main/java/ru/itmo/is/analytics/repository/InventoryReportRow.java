package ru.itmo.is.analytics.repository;

/** Native projection for the current inventory report (PLAYBOOK §14.8). */
public interface InventoryReportRow {

    Long getTypeId();

    String getTypeName();

    Float getSize();

    long getTotal();

    long getRented();

    long getAvailable();

    long getNeedsRepair();

    long getWrittenOff();
}