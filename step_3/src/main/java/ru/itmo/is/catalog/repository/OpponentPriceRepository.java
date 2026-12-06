package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.catalog.domain.OpponentPrice;

import java.util.List;

public interface OpponentPriceRepository extends JpaRepository<OpponentPrice, Long> {

    List<OpponentPrice> findAllByOpponentIdOrderByIdAsc(long opponentId);

    void deleteByOpponentId(long opponentId);
}