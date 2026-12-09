package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.WriteOff;

import java.util.List;

public interface WriteOffRepository extends JpaRepository<WriteOff, Long> {

    List<WriteOff> findAllByInventoryId(long inventoryId);
}