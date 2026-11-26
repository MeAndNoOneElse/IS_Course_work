package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.web.dto.DashboardResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** FR-ANL-1 (PLAYBOOK §9/M8, D-ANL). */
@Service
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;
    private final DbClock dbClock;

    public AnalyticsService(AnalyticsRepository analyticsRepository, DbClock dbClock) {
        this.analyticsRepository = analyticsRepository;
        this.dbClock = dbClock;
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard(LocalDate from, LocalDate to, Long spotId) {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate effectiveFrom = from == null ? today.withDayOfMonth(1) : from;
        LocalDate effectiveTo = to == null ? today : to;

        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный период",
                    List.of(new FieldErrorItem("from",
                            "Дата начала не может быть позже даты окончания")));
        }

        LocalDateTime periodStart = effectiveFrom.atStartOfDay();
        LocalDateTime periodEndExclusive = effectiveTo.plusDays(1).atStartOfDay();

        BigDecimal revenue = money(analyticsRepository.sumBookingRevenue(
                periodStart, periodEndExclusive, spotId));
        BigDecimal expenses = money(money(analyticsRepository.sumPurchases(
                effectiveFrom, effectiveTo, spotId))
                .add(money(analyticsRepository.sumCompletedRepairs(
                        periodStart, periodEndExclusive, spotId))));
        BigDecimal profit = money(revenue.subtract(expenses));

        return new DashboardResponse(
                effectiveFrom,
                effectiveTo,
                spotId,
                revenue,
                expenses,
                profit,
                analyticsRepository.countRents(periodStart, periodEndExclusive, spotId),
                analyticsRepository.countBookings(periodStart, periodEndExclusive, spotId),
                analyticsRepository.countReturns(periodStart, periodEndExclusive, spotId),
                analyticsRepository.countDamages(periodStart, periodEndExclusive, spotId),
                analyticsRepository.countWriteOffs(effectiveFrom, effectiveTo, spotId),
                analyticsRepository.countPurchases(effectiveFrom, effectiveTo, spotId),
                analyticsRepository.countRepairs(periodStart, periodEndExclusive, spotId),
                analyticsRepository.countTransfers(spotId),
                money(analyticsRepository.utilizationPercent(spotId)));
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}