package ru.itmo.is.repair.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.booking.repository.BookingRepository;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RepairCenter;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RepairCenterRepository;
import ru.itmo.is.common.api.RequestStatusApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.repository.InventoryBatchLoader;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PlacementRow;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.mapper.RepairMapper;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.repair.repository.RepairSpecifications;
import ru.itmo.is.repair.web.dto.RepairRequestResponse;
import ru.itmo.is.repair.web.dto.RepairUpdateRequest;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-REP-1…FR-REP-4 (PLAYBOOK §9/M6). */
@Service
public class RepairService {

    private final RepairRequestRepository repairRequestRepository;
    private final RepairCenterRepository repairCenterRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final InventoryBatchLoader inventoryBatchLoader;
    private final BookingRepository bookingRepository;
    private final RepairMapper repairMapper;
    private final DbClock dbClock;
    private final AccessGuard accessGuard;

    public RepairService(RepairRequestRepository repairRequestRepository,
                         RepairCenterRepository repairCenterRepository,
                         InventoryRepository inventoryRepository,
                         InventoryTypeRepository inventoryTypeRepository,
                         InventoryBatchLoader inventoryBatchLoader,
                         BookingRepository bookingRepository,
                         RepairMapper repairMapper,
                         DbClock dbClock,
                         AccessGuard accessGuard) {
        this.repairRequestRepository = repairRequestRepository;
        this.repairCenterRepository = repairCenterRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.inventoryBatchLoader = inventoryBatchLoader;
        this.bookingRepository = bookingRepository;
        this.repairMapper = repairMapper;
        this.dbClock = dbClock;
        this.accessGuard = accessGuard;
    }

    /** FR-REP-1. */
    @Transactional(readOnly = true)
    public PageResponse<RepairRequestResponse> list(RequestStatusApi status, Long spotId,
                                                    Pageable pageable, AppPrincipal principal) {
        Long effectiveSpotId = accessGuard.effectiveSpotFilter(principal, spotId);
        Specification<RepairRequest> specification = Specification.allOf(
                RepairSpecifications.statusIs(status),
                RepairSpecifications.onSpot(effectiveSpotId));
        Page<RepairRequest> page = repairRequestRepository.findAll(specification, pageable);
        return mapPage(page);
    }

    /** FR-REP-2. */
    @Transactional(readOnly = true)
    public RepairRequestResponse get(long id, AppPrincipal principal) {
        RepairRequest request = findRequest(id);
        checkAccess(request, principal);
        return toResponse(request, loadContext(List.of(request)));
    }

    /** FR-REP-3, presence-aware PATCH (C-07). */
    @Transactional
    public RepairRequestResponse update(long id, RepairUpdateRequest update, AppPrincipal principal) {
        RepairRequest request = findRequest(id);
        checkAccess(request, principal);

        if (update == null || update.isEmpty()) {
            throw validationError("body", "Хотя бы одно поле должно быть задано");
        }

        if (update.isPricePresent()) {
            if (update.getPrice() == null) {
                throw validationError("price", "Цена не может быть null");
            }
            if (update.getPrice() < 0f) {
                throw validationError("price", "Цена не может быть отрицательной");
            }
            request.setPrice(update.getPrice());
        }

        if (update.isRepairCenterIdPresent()) {
            if (update.getRepairCenterId() == null) {
                request.setRepairCenterId(null);
            } else {
                if (!repairCenterRepository.existsById(update.getRepairCenterId())) {
                    throw validationError("repairCenterId", "Ремонтный центр не найден");
                }
                request.setRepairCenterId(update.getRepairCenterId());
            }
        }

        if (update.isStatusPresent()) {
            if (update.getStatus() == null) {
                throw validationError("status", "Статус не может быть null");
            }
            applyStatus(request, update.getStatus());
        }

        repairRequestRepository.save(request);
        return toResponse(request, loadContext(List.of(request)));
    }

    /** FR-REP-4. */
    @Transactional
    public RepairRequestResponse complete(long id, AppPrincipal principal) {
        RepairRequest request = findRequest(id);
        checkAccess(request, principal);

        if (request.getStatus() != RequestStatusDb.pending
                && request.getStatus() != RequestStatusDb.in_progress) {
            throw invalidState("Завершить можно только заявку в статусе pending/in_progress");
        }

        request.setStatus(RequestStatusDb.completed);
        request.setCompletedAt(dbClock.now());

        if (request.getInventoryId() != null) {
            Inventory inventory = inventoryRepository.findById(request.getInventoryId()).orElse(null);
            if (inventory != null) {
                inventory.setCondition(InventoryConditionDb.good);
                inventory.setState(bookingRepository.existsFutureBooking(request.getInventoryId())
                        ? InventoryStateDb.booked
                        : InventoryStateDb.available);
                inventoryRepository.save(inventory);
            }
        }

        repairRequestRepository.save(request);
        return toResponse(request, loadContext(List.of(request)));
    }

    private void applyStatus(RepairRequest request, RequestStatusApi target) {
        RequestStatusDb current = request.getStatus();
        boolean allowed = switch (current) {
            case pending -> target == RequestStatusApi.IN_PROGRESS
                    || target == RequestStatusApi.CANCELLED;
            case in_progress -> target == RequestStatusApi.CANCELLED;
            default -> false;
        };
        if (!allowed) {
            throw invalidState("Недопустимый переход статуса заявки на ремонт");
        }

        request.setStatus(EnumBridge.toDb(target, RequestStatusDb.class));
        if (target == RequestStatusApi.IN_PROGRESS && request.getInventoryId() != null) {
            Inventory inventory = inventoryRepository.findById(request.getInventoryId()).orElse(null);
            if (inventory != null) {
                inventory.setState(InventoryStateDb.in_repair);
                inventoryRepository.save(inventory);
            }
        }
    }

    private RepairRequest findRequest(long id) {
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Заявка на ремонт не найдена"));
    }

    private void checkAccess(RepairRequest request, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        PlacementRow placement = inventoryBatchLoader
                .loadPlacements(List.of(request.getInventoryId()))
                .get(request.getInventoryId());
        accessGuard.requireSameSpot(principal, placement == null ? null : placement.spotId());
    }

    private PageResponse<RepairRequestResponse> mapPage(Page<RepairRequest> page) {
        List<RepairRequest> content = page.getContent();
        RepairContext context = loadContext(content);
        List<RepairRequestResponse> items = content.stream()
                .map(request -> toResponse(request, context))
                .toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private RepairContext loadContext(List<RepairRequest> requests) {
        Set<Long> inventoryIds = requests.stream()
                .map(RepairRequest::getInventoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Inventory> inventories = inventoryRepository.findAllByIdIn(inventoryIds).stream()
                .collect(Collectors.toMap(Inventory::getId, inventory -> inventory));

        Set<Long> typeIds = inventories.values().stream()
                .map(Inventory::getTypeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        Map<Long, PlacementRow> placements = inventoryBatchLoader.loadPlacements(inventoryIds);

        Set<Long> centerIds = requests.stream()
                .map(RepairRequest::getRepairCenterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> centerAddresses = repairCenterRepository.findAllByIdIn(centerIds).stream()
                .collect(Collectors.toMap(RepairCenter::getId, RepairCenter::getAddress));

        return new RepairContext(inventories, typeNames, placements, centerAddresses);
    }

    private RepairRequestResponse toResponse(RepairRequest request, RepairContext context) {
        Inventory inventory = request.getInventoryId() == null
                ? null
                : context.inventories().get(request.getInventoryId());
        String typeName = inventory == null || inventory.getTypeId() == null
                ? null
                : context.typeNames().get(inventory.getTypeId());
        Float size = inventory == null ? null : inventory.getSize();
        PlacementRow placement = request.getInventoryId() == null
                ? null
                : context.placements().get(request.getInventoryId());
        String centerAddress = request.getRepairCenterId() == null
                ? null
                : context.centerAddresses().get(request.getRepairCenterId());
        return repairMapper.toResponse(request, typeName, size,
                placement == null ? null : placement.spotId(), centerAddress);
    }

    private static ApiException invalidState(String detail) {
        return new ApiException(ErrorCode.REPAIR_INVALID_STATE, detail);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    private record RepairContext(Map<Long, Inventory> inventories,
                                 Map<Long, String> typeNames,
                                 Map<Long, PlacementRow> placements,
                                 Map<Long, String> centerAddresses) {
    }
}