package ru.itmo.is.common.db;

public enum InventoryStateDb {
    available,
    booked,
    rented,
    needs_repair,
    in_repair,
    in_transfer,
    written_off
}