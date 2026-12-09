package ru.itmo.is.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.catalog.domain.InventoryType;

import java.util.Collection;
import java.util.List;

public interface InventoryTypeRepository extends JpaRepository<InventoryType, Long> {

    List<InventoryType> findAllByOrderByNameAsc();

    List<InventoryType> findAllByIdIn(Collection<Long> ids);
}