package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.catalog.domain.OpponentPrice;

import java.math.BigDecimal;
import java.util.List;

public interface OpponentPriceRepository extends JpaRepository<OpponentPrice, Long> {

    List<OpponentPrice> findAllByOpponentIdOrderByIdAsc(long opponentId);

    void deleteByOpponentId(long opponentId);

    @Query(value = """
            SELECT AVG(op.amount)::numeric FROM opponentprices op
            WHERE op.inventorytype = :typeId AND (:size IS NULL OR op.size = :size)
            """, nativeQuery = true)
    BigDecimal averageAmount(@Param("typeId") long typeId, @Param("size") Float size);
}