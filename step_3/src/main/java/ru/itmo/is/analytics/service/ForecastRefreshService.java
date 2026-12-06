package ru.itmo.is.analytics.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.domain.DemandForecast;
import ru.itmo.is.analytics.domain.DemandForecastId;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.repository.DemandForecastRepository;
import ru.itmo.is.analytics.repository.DemandHistoryRow;
import ru.itmo.is.common.persistence.DbClock;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** FR-ANL-8: deterministic forecast refresh (PLAYBOOK §19.6.1, OI-P2-2). */
@Service
public class ForecastRefreshService {

    private final AnalyticsRepository analyticsRepository;
    private final DemandForecastRepository demandForecastRepository;
    private final DbClock dbClock;

    @PersistenceContext
    private EntityManager entityManager;

    public ForecastRefreshService(AnalyticsRepository analyticsRepository,
                                  DemandForecastRepository demandForecastRepository,
                                  DbClock dbClock) {
        this.analyticsRepository = analyticsRepository;
        this.demandForecastRepository = demandForecastRepository;
        this.dbClock = dbClock;
    }

    @Transactional
    public void refresh() {
        LocalDateTime now = dbClock.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime from = now.minusDays(28);

        demandForecastRepository.deleteFromDate(today);

        List<DemandHistoryRow> history = analyticsRepository.demandHistory(from, now);
        for (DemandHistoryRow row : history) {
            if (row.getIsoDow() == null || row.getRents() == null) {
                continue;
            }
            int amount = (int) Math.round(row.getRents() / 4.0);
            if (amount == 0) {
                continue;
            }
            for (int offset = 1; offset <= 3; offset++) {
                LocalDate forecastDate = today.plusDays(offset);
                if (row.getIsoDow() != forecastDate.getDayOfWeek().getValue()) {
                    continue;
                }
                DemandForecast forecast = new DemandForecast();
                forecast.setId(new DemandForecastId(
                        row.getTypeId(), row.getSpotId(), row.getSize(), forecastDate));
                forecast.setAmount(amount);
                entityManager.persist(forecast);
            }
        }
    }
}