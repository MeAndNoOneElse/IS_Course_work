package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.Purchase;

import java.util.List;
import java.util.Optional;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    boolean existsByTypeId(long typeId);

    List<Purchase> findAllByInventoryId(long inventoryId);

    Optional<Purchase> findTopByInventoryIdOrderByDateDescIdDesc(long inventoryId);
}