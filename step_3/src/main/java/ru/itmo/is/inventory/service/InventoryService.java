package ru.itmo.is.inventory.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RepairCenter;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RepairCenterRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.common.db.WriteOffReasonDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.domain.PricingId;
import ru.itmo.is.inventory.domain.WriteOff;
import ru.itmo.is.inventory.mapper.InventoryMapper;
import ru.itmo.is.inventory.repository.InventoryBatchLoader;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.InventorySpecifications;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.inventory.repository.PlacementRow;
import ru.itmo.is.inventory.repository.WriteOffRepository;
import ru.itmo.is.inventory.web.dto.DamageRequest;
import ru.itmo.is.inventory.web.dto.InventoryItemResponse;
import ru.itmo.is.inventory.web.dto.InventorySearchCriteria;
import ru.itmo.is.inventory.web.dto.PricingRequest;
import ru.itmo.is.inventory.web.dto.WriteOffRequest;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.mapper.RepairMapper;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.repair.web.dto.RepairRequestResponse;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-INV-1/2/4/5 (PLAYBOOK §9/M4). */
@Service
public class InventoryService {

    private static final Set<InventoryStateDb> WRITE_OFF_BLOCKED_STATES = Set.of(
            InventoryStateDb.rented, InventoryStateDb.in_transfer, InventoryStateDb.written_off);

    private static final Set<InventoryStateDb> DAMAGE_BLOCKED_STATES = Set.of(
            InventoryStateDb.rented, InventoryStateDb.in_transfer, InventoryStateDb.written_off);

    private static final List<RequestStatusDb> OPEN_REPAIR_STATUSES = List.of(
            RequestStatusDb.pending, RequestStatusDb.in_progress);

    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final InventoryBatchLoader inventoryBatchLoader;
    private final InventoryMapper inventoryMapper;
    private final WriteOffRepository writeOffRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final RepairCenterRepository repairCenterRepository;
    private final RepairMapper repairMapper;
    private final AccessGuard accessGuard;
    private final PricingRepository pricingRepository;
    private final RentalSpotRepository rentalSpotRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public InventoryService(InventoryRepository inventoryRepository,
                            InventoryTypeRepository inventoryTypeRepository,
                            InventoryBatchLoader inventoryBatchLoader,
                            InventoryMapper inventoryMapper,
                            WriteOffRepository writeOffRepository,
                            RepairRequestRepository repairRequestRepository,
                            RepairCenterRepository repairCenterRepository,
                            RepairMapper repairMapper,
                            AccessGuard accessGuard,
                            PricingRepository pricingRepository,
                            RentalSpotRepository rentalSpotRepository) {
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.inventoryBatchLoader = inventoryBatchLoader;
        this.inventoryMapper = inventoryMapper;
        this.writeOffRepository = writeOffRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.repairCenterRepository = repairCenterRepository;
        this.repairMapper = repairMapper;
        this.accessGuard = accessGuard;
        this.pricingRepository = pricingRepository;
        this.rentalSpotRepository = rentalSpotRepository;
    }

    /** FR-INV-1. */
    @Transactional(readOnly = true)
    public PageResponse<InventoryItemResponse> list(InventorySearchCriteria criteria,
                                                    Pageable pageable,
                                                    AppPrincipal principal) {
        accessGuard.requireEmployeeSpot(principal);
        Long effectiveSpotId = accessGuard.effectiveSpotFilter(principal, criteria.spotId());

        Specification<Inventory> specification = Specification.allOf(
                InventorySpecifications.spotIs(effectiveSpotId),
                InventorySpecifications.typeIs(criteria.typeId()),
                InventorySpecifications.sizeIs(criteria.itemSize()),
                InventorySpecifications.stateIs(EnumBridge.toDb(
                        criteria.state(), InventoryStateDb.class)),
                InventorySpecifications.conditionIs(EnumBridge.toDb(
                        criteria.condition(), InventoryConditionDb.class)),
                InventorySpecifications.searchTypeName(criteria.search()));

        Page<Inventory> page = inventoryRepository.findAll(specification, pageable);
        List<Inventory> content = page.getContent();

        Set<Long> typeIds = content.stream()
                .map(Inventory::getTypeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        Map<Long, PlacementRow> placements = inventoryBatchLoader.loadPlacements(
                content.stream().map(Inventory::getId).toList());

        List<InventoryItemResponse> items = content.stream()
                .map(inventory -> inventoryMapper.toResponse(
                        inventory,
                        typeNames.get(inventory.getTypeId()),
                        placements.get(inventory.getId())))
                .toList();

        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    /** FR-INV-2; OI-7 — fail-closed для не-MANAGER, если размещения нет. */
    @Transactional(readOnly = true)
    public InventoryItemResponse get(long id, AppPrincipal principal) {
        Inventory inventory = findInventory(id);
        PlacementRow placement = inventoryBatchLoader.loadPlacements(List.of(id)).get(id);
        accessGuard.requireSameSpot(principal, placement == null ? null : placement.spotId());

        String typeName = inventoryTypeRepository.findById(inventory.getTypeId())
                .map(InventoryType::getName)
                .orElse(null);
        return inventoryMapper.toResponse(inventory, typeName, placement);
    }

    /** FR-INV-4: JPA-insert WriteOff; остальное делает trg_process_writeoff. */
    @Transactional
    public void writeOff(long id, WriteOffRequest request) {
        Inventory inventory = findInventory(id);
        if (WRITE_OFF_BLOCKED_STATES.contains(inventory.getState())) {
            throw new ApiException(ErrorCode.INVENTORY_NOT_AVAILABLE,
                    "Инвентарь нельзя списать в текущем состоянии");
        }

        WriteOff writeOff = new WriteOff();
        writeOff.setInventoryId(id);
        writeOff.setReason(EnumBridge.toDb(request.reason(), WriteOffReasonDb.class));
        writeOff.setExploitationDuration(request.exploitationDays() == null
                ? null
                : Duration.ofDays(request.exploitationDays()));
        writeOffRepository.saveAndFlush(writeOff);
    }

    /** FR-INV-5: повреждение фиксируется в сервисе, триггеров нет. */
    @Transactional
    public RepairRequestResponse registerDamage(long id, DamageRequest request, AppPrincipal principal) {
        Inventory inventory = findInventory(id);
        PlacementRow placement = inventoryBatchLoader.loadPlacements(List.of(id)).get(id);
        accessGuard.requireSameSpot(principal, placement == null ? null : placement.spotId());

        if (repairRequestRepository.existsByInventoryIdAndStatusIn(id, OPEN_REPAIR_STATUSES)) {
            throw new ApiException(ErrorCode.REPAIR_INVALID_STATE,
                    "По инвентарю уже есть открытая заявка на ремонт");
        }
        if (DAMAGE_BLOCKED_STATES.contains(inventory.getState())) {
            throw new ApiException(ErrorCode.REPAIR_INVALID_STATE,
                    "Инвентарь нельзя повредить в текущем состоянии");
        }

        RepairCenter repairCenter = null;
        if (request.repairCenterId() != null) {
            repairCenter = repairCenterRepository.findById(request.repairCenterId())
                    .orElseThrow(() -> validationError("repairCenterId",
                            "Ремонтный центр не найден"));
        }

        inventory.setCondition(InventoryConditionDb.damaged);
        inventory.setState(InventoryStateDb.needs_repair);
        inventoryRepository.save(inventory);

        RepairRequest repairRequest = new RepairRequest();
        repairRequest.setInventoryId(id);
        repairRequest.setRepairCenterId(request.repairCenterId());
        repairRequest.setPrice(0f);
        repairRequest.setStatus(RequestStatusDb.pending);
        repairRequest.setDescription(request.description());

        RepairRequest saved = repairRequestRepository.saveAndFlush(repairRequest);
        entityManager.refresh(saved);

        String typeName = inventoryTypeRepository.findById(inventory.getTypeId())
                .map(InventoryType::getName)
                .orElse(null);
        String repairCenterAddress = repairCenter == null ? null : repairCenter.getAddress();
        return repairMapper.toResponse(saved, typeName, inventory.getSize(),
                placement == null ? null : placement.spotId(), repairCenterAddress);
    }

    /** FR-INV-7: upsert of the rental price for a spot (PLAYBOOK §14.5). */
    @Transactional
    public void setPricing(long inventoryId, PricingRequest request) {
        findInventory(inventoryId);
        if (!rentalSpotRepository.existsById(request.spotId())) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Точка проката не найдена");
        }

        PricingId pricingId = new PricingId(inventoryId, request.spotId());
        Pricing pricing = pricingRepository.findById(pricingId).orElseGet(() -> {
            Pricing created = new Pricing();
            created.setId(pricingId);
            return created;
        });
        pricing.setPrice(request.price());
        pricingRepository.saveAndFlush(pricing);
    }
    private Inventory findInventory(long id) {
        return inventoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Инвентарь не найден"));
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}