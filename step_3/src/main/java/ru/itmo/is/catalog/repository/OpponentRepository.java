package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.catalog.domain.Opponent;

import java.util.List;

public interface OpponentRepository extends JpaRepository<Opponent, Long> {

    List<Opponent> findAllByOrderByIdAsc();
}