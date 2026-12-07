package ru.itmo.is.analytics.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.analytics.domain.DemandForecast;
import ru.itmo.is.analytics.domain.DemandForecastId;

import java.time.LocalDate;
import java.util.List;

public interface DemandForecastRepository
        extends JpaRepository<DemandForecast, DemandForecastId> {

    @Query("""
            select f from DemandForecast f
            where f.id.forecastDate between :from and :to
              and (:spotId is null or f.id.spotId = :spotId)
              and (:typeId is null or f.id.inventoryTypeId = :typeId)
              and (:size is null or f.id.size = :size)
            order by f.id.forecastDate asc, f.id.spotId asc,
                     f.id.inventoryTypeId asc, f.id.size asc
            """)
    List<DemandForecast> findForecast(@Param("from") LocalDate from,
                                      @Param("to") LocalDate to,
                                      @Param("spotId") Long spotId,
                                      @Param("typeId") Long typeId,
                                      @Param("size") Float size);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from DemandForecast f where f.id.forecastDate >= :date")
    int deleteFromDate(@Param("date") LocalDate date);
}