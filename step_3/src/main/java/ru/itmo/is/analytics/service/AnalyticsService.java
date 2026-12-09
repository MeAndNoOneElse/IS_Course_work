package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.web.dto.DashboardResponse;
import ru.itmo.is.analytics.web.dto.FinancialReportResponse;
import ru.itmo.is.analytics.web.dto.FinancialRowResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportRowResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** FR-ANL-1/2/3 (PLAYBOOK §9/M8 and §14.8/M12, D-ANL). */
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
            throw invalidPeriod();
        }

        LocalDateTime periodStart = effectiveFrom.atStartOfDay();
        LocalDateTime periodEndExclusive = effectiveTo.plusDays(1).atStartOfDay();

        // fixes #16/#5: выручка по точке = брони по BookingStart + закрытые аренды по CompletedAt.
        // Бронь удаляется при выдаче аренды (pl/pgsql), поэтому двойного счёта нет.
        BigDecimal revenue = money(analyticsRepository.sumBookingRevenue(
                periodStart, periodEndExclusive, spotId))
                .add(money(analyticsRepository.sumRentRevenue(
                        periodStart, periodEndExclusive, spotId)));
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

    /** FR-ANL-2. */
    @Transactional(readOnly = true)
    public FinancialReportResponse financial(LocalDate from, LocalDate to, Long spotId) {
        Period period = resolvePeriod(from, to);

        BigDecimal rentIncome = money(analyticsRepository.sumBookingRevenue(
                period.start(), period.endExclusive(), spotId));
        BigDecimal purchases = money(analyticsRepository.sumPurchases(
                period.from(), period.to(), spotId));
        BigDecimal repairs = money(analyticsRepository.sumCompletedRepairs(
                period.start(), period.endExclusive(), spotId));

        BigDecimal income = rentIncome;
        BigDecimal expenses = money(purchases.add(repairs));
        BigDecimal profit = money(income.subtract(expenses));

        return new FinancialReportResponse(
                period.from(),
                period.to(),
                spotId,
                List.of(
                        new FinancialRowResponse("rent_income", rentIncome),
                        new FinancialRowResponse("purchases", purchases),
                        new FinancialRowResponse("repairs", repairs)),
                income,
                expenses,
                profit);
    }

    /** FR-ANL-3; from/to are echoed only (OI-P1-3). */
    @Transactional(readOnly = true)
    public InventoryReportResponse inventoryReport(LocalDate from, LocalDate to,
                                                   Long spotId, Long typeId) {
        Period period = resolvePeriod(from, to);
        List<InventoryReportRowResponse> rows = analyticsRepository.inventoryReport(spotId, typeId)
                .stream()
                .map(row -> new InventoryReportRowResponse(
                        row.getTypeId(),
                        row.getTypeName(),
                        row.getSize(),
                        row.getTotal(),
                        row.getRented(),
                        row.getAvailable(),
                        row.getNeedsRepair(),
                        row.getWrittenOff(),
                        utilization(row.getRented(), row.getTotal())))
                .toList();
        return new InventoryReportResponse(period.from(), period.to(), spotId, rows);
    }

    private Period resolvePeriod(LocalDate from, LocalDate to) {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate effectiveFrom = from == null ? today.withDayOfMonth(1) : from;
        LocalDate effectiveTo = to == null ? today : to;
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw invalidPeriod();
        }
        return new Period(
                effectiveFrom,
                effectiveTo,
                effectiveFrom.atStartOfDay(),
                effectiveTo.plusDays(1).atStartOfDay());
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal utilization(long rented, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(rented)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private static ApiException invalidPeriod() {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный период",
                List.of(new FieldErrorItem("from",
                        "Дата начала не может быть позже даты окончания")));
    }

    private record Period(LocalDate from, LocalDate to,
                          LocalDateTime start, LocalDateTime endExclusive) {
    }
}