package ru.itmo.is.inventory.repository;

import java.math.BigDecimal;

/** Native projection for pricing statistics (PLAYBOOK §19.6.2). */
public interface PriceStatsRow {

    BigDecimal getAvgPrice();

    BigDecimal getMinPrice();

    BigDecimal getMaxPrice();
}