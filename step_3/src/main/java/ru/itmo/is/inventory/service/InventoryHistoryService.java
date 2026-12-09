package ru.itmo.is.inventory.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.inventory.mapper.InventoryExtrasMapper;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PlacementHeaderRow;
import ru.itmo.is.inventory.repository.PurchaseRepository;
import ru.itmo.is.inventory.repository.WriteOffRepository;
import ru.itmo.is.inventory.web.dto.HistoryEntryResponse;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.rent.repository.RentRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** FR-INV-6: union of purchases, rents, repairs and write-offs (PLAYBOOK §14.5). */
@Service
public class InventoryHistoryService {

    private final InventoryRepository inventoryRepository;
    private final PurchaseRepository purchaseRepository;
    private final RentRepository rentRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final WriteOffRepository writeOffRepository;
    private final InventoryExtrasMapper inventoryExtrasMapper;
    private final AccessGuard accessGuard;

    public InventoryHistoryService(InventoryRepository inventoryRepository,
                                   PurchaseRepository purchaseRepository,
                                   RentRepository rentRepository,
                                   RepairRequestRepository repairRequestRepository,
                                   WriteOffRepository writeOffRepository,
                                   InventoryExtrasMapper inventoryExtrasMapper,
                                   AccessGuard accessGuard) {
        this.inventoryRepository = inventoryRepository;
        this.purchaseRepository = purchaseRepository;
        this.rentRepository = rentRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.writeOffRepository = writeOffRepository;
        this.inventoryExtrasMapper = inventoryExtrasMapper;
        this.accessGuard = accessGuard;
    }

    @Transactional(readOnly = true)
    public List<HistoryEntryResponse> history(long inventoryId, AppPrincipal principal) {
        inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Инвентарь не найден"));

        List<PlacementHeaderRow> placements = inventoryRepository.findPlacementHeader(inventoryId);
        Long spotId = placements.isEmpty() ? null : placements.get(0).spotId();
        accessGuard.requireSameSpot(principal, spotId);

        List<HistoryEntryResponse> entries = new ArrayList<>();
        purchaseRepository.findAllByInventoryId(inventoryId)
                .forEach(purchase -> entries.add(inventoryExtrasMapper.purchaseEntry(purchase)));
        rentRepository.findAllByInventoryId(inventoryId)
                .forEach(rent -> entries.add(inventoryExtrasMapper.rentEntry(rent)));
        repairRequestRepository.findAllByInventoryId(inventoryId)
                .forEach(repair -> entries.add(inventoryExtrasMapper.repairEntry(repair)));
        writeOffRepository.findAllByInventoryId(inventoryId)
                .forEach(writeOff -> entries.add(inventoryExtrasMapper.writeOffEntry(writeOff)));

        entries.sort((left, right) -> {
            int byDate = compareDatesDesc(left.date(), right.date());
            if (byDate != 0) {
                return byDate;
            }
            int byType = left.type().compareTo(right.type());
            if (byType != 0) {
                return byType;
            }
            return Long.compare(right.referenceId(), left.referenceId());
        });
        return entries;
    }

    private static int compareDatesDesc(LocalDateTime left, LocalDateTime right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return right.compareTo(left);
    }
}