package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.Purchase;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    boolean existsByTypeId(long typeId);
}