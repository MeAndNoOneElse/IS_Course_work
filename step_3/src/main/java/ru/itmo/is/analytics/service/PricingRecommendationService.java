package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.repository.ForecastAggregateRow;
import ru.itmo.is.analytics.repository.InventoryReportRow;
import ru.itmo.is.analytics.web.dto.PricingRecommendationResponse;
import ru.itmo.is.catalog.repository.OpponentPriceRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.inventory.repository.PriceStatsRow;
import ru.itmo.is.inventory.repository.PricingRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/** FR-ANL-9: pricing recommendation (PLAYBOOK §19.6.2, OI-P2-3). */
@Service
public class PricingRecommendationService {

    private static final BigDecimal MULTIPLIER_HIGH_DEMAND = new BigDecimal("1.15");
    private static final BigDecimal MULTIPLIER_HIGH_UTILIZATION = new BigDecimal("1.10");
    private static final BigDecimal MULTIPLIER_ZERO_DEMAND = new BigDecimal("0.95");
    private static final BigDecimal MULTIPLIER_BALANCED = new BigDecimal("1.00");

    private final RentalSpotRepository rentalSpotRepository;
    private final PricingRepository pricingRepository;
    private final OpponentPriceRepository opponentPriceRepository;
    private final AnalyticsRepository analyticsRepository;

    public PricingRecommendationService(RentalSpotRepository rentalSpotRepository,
                                        PricingRepository pricingRepository,
                                        OpponentPriceRepository opponentPriceRepository,
                                        AnalyticsRepository analyticsRepository) {
        this.rentalSpotRepository = rentalSpotRepository;
        this.pricingRepository = pricingRepository;
        this.opponentPriceRepository = opponentPriceRepository;
        this.analyticsRepository = analyticsRepository;
    }

    @Transactional(readOnly = true)
    public PricingRecommendationResponse recommend(long spotId, long typeId, Float size) {
        if (size != null && size <= 0f) {
            throw validationError("size", "Размер должен быть больше 0");
        }
        if (!rentalSpotRepository.existsById(spotId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Точка проката не найдена");
        }

        PriceStatsRow stats = pricingRepository.priceStats(spotId, typeId, size);
        BigDecimal currentPrice = scale2OrNull(stats == null ? null : stats.getAvgPrice());
        BigDecimal minPrice = scale2OrNull(stats == null ? null : stats.getMinPrice());
        BigDecimal maxPrice = scale2OrNull(stats == null ? null : stats.getMaxPrice());
        BigDecimal competitorAverage = scale2OrNull(
                opponentPriceRepository.averageAmount(typeId, size));

        BigDecimal base = currentPrice != null ? currentPrice : competitorAverage;
        if (base == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Нет данных для рекомендации цены");
        }

        long demand = 0L;
        for (ForecastAggregateRow row : analyticsRepository.sumForecastCurrent(spotId)) {
            if (Objects.equals(row.getTypeId(), typeId)
                    && (size == null || Objects.equals(row.getSize(), size))) {
                demand += row.getAmount() == null ? 0L : row.getAmount();
            }
        }

        long total = 0L;
        long rented = 0L;
        for (InventoryReportRow row : analyticsRepository.inventoryReport(spotId, typeId)) {
            if (size == null || Objects.equals(row.getSize(), size)) {
                total += row.getTotal();
                rented += row.getRented();
            }
        }
        double utilization = total == 0L ? 0.0 : (double) rented / (double) total;

        BigDecimal multiplier;
        if (demand >= 2 * total && total > 0) {
            multiplier = MULTIPLIER_HIGH_DEMAND;
        } else if (demand > 0 && utilization >= 0.7) {
            multiplier = MULTIPLIER_HIGH_UTILIZATION;
        } else if (demand == 0) {
            multiplier = MULTIPLIER_ZERO_DEMAND;
        } else {
            multiplier = MULTIPLIER_BALANCED;
        }

        BigDecimal recommendedPrice = base.multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);
        String reason = "Спрос за 3 дня: " + demand
                + ", загрузка: " + BigDecimal.valueOf(utilization * 100)
                        .setScale(2, RoundingMode.HALF_UP).toPlainString() + "%"
                + ", коэффициент: " + multiplier.toPlainString();

        return new PricingRecommendationResponse(
                spotId,
                typeId,
                size,
                currentPrice,
                recommendedPrice,
                minPrice,
                maxPrice,
                reason);
    }

    private static BigDecimal scale2OrNull(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}