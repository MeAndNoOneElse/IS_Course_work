package ru.itmo.is.repair.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.repair.domain.RepairRequest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long>,
        JpaSpecificationExecutor<RepairRequest> {

    boolean existsByInventoryIdAndStatusIn(long inventoryId, Collection<RequestStatusDb> statuses);

    boolean existsByInventoryIdAndStatus(long inventoryId, RequestStatusDb status);

    boolean existsByRepairCenterId(long repairCenterId);

    List<RepairRequest> findAllByInventoryId(long inventoryId);

    Optional<RepairRequest> findTopByInventoryIdAndPriceGreaterThanOrderByIdDesc(long inventoryId, float price);
}