package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.catalog.domain.RepairCenter;

import java.util.Collection;
import java.util.List;

public interface RepairCenterRepository extends JpaRepository<RepairCenter, Long> {

    List<RepairCenter> findAllByIdIn(Collection<Long> ids);

    List<RepairCenter> findAllByOrderByIdAsc();
}