package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.domain.DemandForecast;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.repository.AvailableStockRow;
import ru.itmo.is.analytics.repository.DemandForecastRepository;
import ru.itmo.is.analytics.web.dto.ForecastItemResponse;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.common.api.DemandLevelApi;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-ANL-6: demand forecast (PLAYBOOK §14.9).
 *
 *  <p>fixes round-3 #10: в каждой строке возвращается {@code availableNow} —
 *  текущее количество свободных предметов этой пары (тип, размер) на точке.
 *  fixes round-3 #9: фильтры typeId/size.</p>
 */
@Service
public class ForecastService {

    private final DemandForecastRepository demandForecastRepository;
    private final AnalyticsRepository analyticsRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final DbClock dbClock;

    public ForecastService(DemandForecastRepository demandForecastRepository,
                           AnalyticsRepository analyticsRepository,
                           InventoryTypeRepository inventoryTypeRepository,
                           DbClock dbClock) {
        this.demandForecastRepository = demandForecastRepository;
        this.analyticsRepository = analyticsRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.dbClock = dbClock;
    }

    @Transactional(readOnly = true)
    public List<ForecastItemResponse> forecast(LocalDate from, LocalDate to, Long spotId,
                                               Long typeId, Float size) {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate effectiveFrom = from == null ? today : from;
        LocalDate effectiveTo = to == null ? today.plusDays(3) : to;
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw invalidPeriod();
        }

        List<DemandForecast> forecasts = demandForecastRepository.findForecast(
                effectiveFrom, effectiveTo, spotId, typeId, size);
        if (forecasts.isEmpty()) {
            return List.of();
        }

        Set<Long> typeIds = forecasts.stream()
                .map(forecast -> forecast.getId().getInventoryTypeId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = typeIds.isEmpty()
                ? Map.of()
                : inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                        .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        Map<String, Long> availableNow = availableNow();

        long maxAmount = forecasts.stream()
                .mapToLong(ForecastService::amountOf)
                .max()
                .orElse(0L);

        return forecasts.stream()
                .map(forecast -> {
                    long amount = amountOf(forecast);
                    long available = availableNow.getOrDefault(availableKey(
                            forecast.getId().getInventoryTypeId(),
                            forecast.getId().getSize(),
                            forecast.getId().getSpotId()), 0L);
                    return new ForecastItemResponse(
                            forecast.getId().getForecastDate(),
                            forecast.getId().getSpotId(),
                            forecast.getId().getInventoryTypeId(),
                            typeNames.get(forecast.getId().getInventoryTypeId()),
                            forecast.getId().getSize(),
                            amount,
                            available,
                            demandLevel(amount, maxAmount));
                })
                .toList();
    }

    private static String availableKey(Long typeId, Float size, Long spotId) {
        return typeId + ":" + size + ":" + spotId;
    }

    /** Свод «сколько свободных предметов пары (тип, размер) лежит на точке». */
    private Map<String, Long> availableNow() {
        Map<String, Long> result = new HashMap<>();
        for (AvailableStockRow row : analyticsRepository.availableStock()) {
            if (row.getTypeId() == null || row.getSize() == null || row.getSpotId() == null) {
                continue;
            }
            result.put(availableKey(row.getTypeId(), row.getSize(), row.getSpotId()),
                    row.getAvailable());
        }
        return result;
    }

    private static long amountOf(DemandForecast forecast) {
        return forecast.getAmount() == null ? 0L : forecast.getAmount();
    }

    private static DemandLevelApi demandLevel(long amount, long max) {
        if (max <= 0) {
            return DemandLevelApi.LOW;
        }
        if (amount * 10 >= max * 8) {
            return DemandLevelApi.PEAK;
        }
        if (amount * 10 >= max * 6) {
            return DemandLevelApi.HIGH;
        }
        if (amount * 10 >= max * 3) {
            return DemandLevelApi.MEDIUM;
        }
        return DemandLevelApi.LOW;
    }

    private static ApiException invalidPeriod() {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный период",
                List.of(new FieldErrorItem("from",
                        "Дата начала не может быть позже даты окончания")));
    }
}
