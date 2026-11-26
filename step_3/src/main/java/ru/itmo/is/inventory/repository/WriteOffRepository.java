package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.WriteOff;

public interface WriteOffRepository extends JpaRepository<WriteOff, Long> {
}