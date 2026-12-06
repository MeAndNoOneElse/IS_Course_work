package ru.itmo.is.transfer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.transfer.domain.PackageItem;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PackageItemRepository extends JpaRepository<PackageItem, Long> {

    List<PackageItem> findAllByTransferId(long transferId);

    List<PackageItem> findAllByTransferIdIn(Collection<Long> transferIds);

    boolean existsByTransferIdAndInventoryId(long transferId, long inventoryId);

    boolean existsByInventoryIdAndTransferIdNot(long inventoryId, long transferId);

    boolean existsByInventoryId(long inventoryId);

    long countByTransferId(long transferId);

    Optional<PackageItem> findByTransferIdAndInventoryId(long transferId, long inventoryId);
}