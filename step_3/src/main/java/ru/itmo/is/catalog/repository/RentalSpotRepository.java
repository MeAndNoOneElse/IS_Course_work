package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.catalog.domain.RentalSpot;

import java.util.Collection;
import java.util.List;

public interface RentalSpotRepository extends JpaRepository<RentalSpot, Long> {

    List<RentalSpot> findAllByOrderByIdAsc();

    List<RentalSpot> findAllByIdIn(Collection<Long> ids);
}