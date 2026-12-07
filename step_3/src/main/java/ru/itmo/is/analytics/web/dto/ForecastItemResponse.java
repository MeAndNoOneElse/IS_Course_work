package ru.itmo.is.analytics.web.dto;

import ru.itmo.is.common.api.DemandLevelApi;

import java.time.LocalDate;

/** Forecast item (PLAYBOOK §14.9, FR-ANL-6). */
public record ForecastItemResponse(LocalDate forecastDate, Long spotId, Long typeId,
                                   String typeName, Float size, long amount,
                                   long availableNow,
                                   DemandLevelApi demandLevel) {
}