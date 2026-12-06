package ru.itmo.is.inventory.repository;

/** Первое размещение предмета для истории (PLAYBOOK §14.5, OQ-20). */
public record PlacementHeaderRow(long spotId, String spotAddress) {

    /** Compatibility constructor for JPQL constructor expressions (path returns Long). */
    public PlacementHeaderRow(Long spotId, String spotAddress) {
        this(spotId == null ? 0L : spotId, spotAddress);
    }
}