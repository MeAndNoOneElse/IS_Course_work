package ru.itmo.is.inventory.service;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.api.RepairActionApi;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Purchase;
import ru.itmo.is.inventory.mapper.InventoryExtrasMapper;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PurchaseRepository;
import ru.itmo.is.inventory.web.dto.AttentionItemResponse;
import ru.itmo.is.inventory.web.dto.RepairRecommendationResponse;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.repository.RepairRequestRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-INV-8/9: attention list and repair recommendation (PLAYBOOK §14.5). */
@Service
public class InventoryInsightsService {

    private static final BigDecimal EXPENSIVE_REPAIR_RATIO = new BigDecimal("0.6");

    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final PurchaseRepository purchaseRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final InStockRepository inStockRepository;
    private final RentalSpotRepository rentalSpotRepository;
    private final InventoryExtrasMapper inventoryExtrasMapper;
    private final DbClock dbClock;

    public InventoryInsightsService(InventoryRepository inventoryRepository,
                                    InventoryTypeRepository inventoryTypeRepository,
                                    PurchaseRepository purchaseRepository,
                                    RepairRequestRepository repairRequestRepository,
                                    InStockRepository inStockRepository,
                                    RentalSpotRepository rentalSpotRepository,
                                    InventoryExtrasMapper inventoryExtrasMapper,
                                    DbClock dbClock) {
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.purchaseRepository = purchaseRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.inStockRepository = inStockRepository;
        this.rentalSpotRepository = rentalSpotRepository;
        this.inventoryExtrasMapper = inventoryExtrasMapper;
        this.dbClock = dbClock;
    }

    /** FR-INV-8 / OI-P1-4 / OQ-15. */
    @Transactional(readOnly = true)
    public List<AttentionItemResponse> attention(Long spotId) {
        List<Inventory> content = inventoryRepository.findAll(
                attentionSpecification(spotId), Sort.by(Sort.Direction.ASC, "id"));
        if (content.isEmpty()) {
            return List.of();
        }

        Set<Long> typeIds = content.stream()
                .map(Inventory::getTypeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = typeIds.isEmpty()
                ? Map.of()
                : inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                        .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        Map<Long, Long> spotByInventory = new HashMap<>();
        List<Long> inventoryIds = content.stream().map(Inventory::getId).toList();
        for (InStock inStock : inStockRepository.findAllByIdInventoryIdIn(inventoryIds)) {
            Long inventoryId = inStock.getId().getInventoryId();
            Long currentSpotId = inStock.getId().getSpotId();
            if (inventoryId == null || currentSpotId == null) {
                continue;
            }
            spotByInventory.merge(inventoryId, currentSpotId, Math::min);
        }

        Set<Long> spotIds = new HashSet<>(spotByInventory.values());
        Map<Long, String> addresses = spotIds.isEmpty()
                ? Map.of()
                : rentalSpotRepository.findAllByIdIn(spotIds).stream()
                        .collect(Collectors.toMap(RentalSpot::getId, RentalSpot::getAddress));

        return content.stream()
                .map(inventory -> {
                    Long itemSpotId = spotByInventory.get(inventory.getId());
                    String spotAddress = itemSpotId == null ? null : addresses.get(itemSpotId);
                    return inventoryExtrasMapper.toAttention(inventory,
                            typeNames.get(inventory.getTypeId()), itemSpotId, spotAddress);
                })
                .toList();
    }

    /** FR-INV-9 / OI-P1-5. */
    @Transactional(readOnly = true)
    public RepairRecommendationResponse repairRecommendation(long inventoryId) {
        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Инвентарь не найден"));
        InventoryType type = inventoryTypeRepository.findById(inventory.getTypeId()).orElse(null);

        Optional<Purchase> latestPurchase =
                purchaseRepository.findTopByInventoryIdOrderByDateDescIdDesc(inventoryId);
        List<Purchase> purchases = purchaseRepository.findAllByInventoryId(inventoryId);
        Optional<RepairRequest> latestRepair =
                repairRequestRepository.findTopByInventoryIdAndPriceGreaterThanOrderByIdDesc(inventoryId, 0f);

        BigDecimal newItemPrice = latestPurchase
                .map(purchase -> InventoryExtrasMapper.money(purchase.getPrice()))
                .orElse(null);
        BigDecimal repairCost = latestRepair
                .map(repair -> InventoryExtrasMapper.money(repair.getPrice()))
                .orElse(null);
        Integer remainingDurabilityDays = remainingDurabilityDays(type, purchases);

        InventoryStateDb state = inventory.getState();
        InventoryConditionDb condition = inventory.getCondition();
        List<String> reasons = new ArrayList<>();
        RepairActionApi action;

        if (state == InventoryStateDb.written_off) {
            action = RepairActionApi.WRITE_OFF;
            reasons.add("Предмет уже списан");
        } else if (repairCost != null && newItemPrice != null
                && repairCost.compareTo(newItemPrice.multiply(EXPENSIVE_REPAIR_RATIO)) > 0) {
            action = RepairActionApi.WRITE_OFF;
            reasons.add("Стоимость ремонта " + repairCost.toPlainString()
                    + " превышает 60% цены нового предмета " + newItemPrice.toPlainString());
        } else if (remainingDurabilityDays != null && remainingDurabilityDays == 0) {
            action = RepairActionApi.WRITE_OFF;
            reasons.add("Ресурс эксплуатации исчерпан (остаток 0 дней)");
        } else if (condition == InventoryConditionDb.damaged
                || state == InventoryStateDb.needs_repair
                || state == InventoryStateDb.in_repair) {
            action = RepairActionApi.REPAIR;
            if (condition == InventoryConditionDb.damaged) {
                reasons.add("Состояние предмета: DAMAGED");
            }
            if (state == InventoryStateDb.needs_repair || state == InventoryStateDb.in_repair) {
                reasons.add("Статус предмета: " + state.name().toUpperCase(Locale.ROOT));
            }
            if (repairCost != null && newItemPrice != null) {
                reasons.add("Стоимость ремонта " + repairCost.toPlainString()
                        + " не превышает 60% цены нового предмета " + newItemPrice.toPlainString());
            }
        } else {
            action = RepairActionApi.DEFER;
        }
        if (reasons.isEmpty()) {
            reasons.add("Показаний к ремонту или списанию нет");
        }

        return inventoryExtrasMapper.toRepairRecommendation(inventoryId, action, repairCost,
                newItemPrice, remainingDurabilityDays, reasons);
    }

    private Integer remainingDurabilityDays(InventoryType type, List<Purchase> purchases) {
        if (type == null || type.getDurability() == null) {
            return null;
        }
        LocalDate firstPurchaseDate = purchases.stream()
                .map(Purchase::getDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(null);
        if (firstPurchaseDate == null) {
            return null;
        }
        long usedDays = Math.max(0,
                ChronoUnit.DAYS.between(firstPurchaseDate, dbClock.now().toLocalDate()));
        long remainingDays = type.getDurability().toDays() - usedDays;
        return (int) Math.max(0, remainingDays);
    }

    private static Specification<Inventory> attentionSpecification(Long spotId) {
        return (root, query, criteriaBuilder) -> {
            Predicate problematic = criteriaBuilder.or(
                    criteriaBuilder.equal(root.get("condition"), InventoryConditionDb.damaged),
                    criteriaBuilder.equal(root.get("state"), InventoryStateDb.needs_repair),
                    criteriaBuilder.equal(root.get("state"), InventoryStateDb.in_repair),
                    criteriaBuilder.greaterThanOrEqualTo(root.get("bookingPercent"), 70f));
            if (spotId == null) {
                return problematic;
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<InStock> inStock = subquery.from(InStock.class);
            subquery.select(criteriaBuilder.literal(1L));
            subquery.where(
                    criteriaBuilder.equal(inStock.get("id").get("inventoryId"), root.get("id")),
                    criteriaBuilder.equal(inStock.get("id").get("spotId"), spotId));
            return criteriaBuilder.and(problematic, criteriaBuilder.exists(subquery));
        };
    }
}