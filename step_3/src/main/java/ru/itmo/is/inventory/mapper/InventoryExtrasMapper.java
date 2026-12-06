package ru.itmo.is.inventory.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;
import ru.itmo.is.common.api.RepairActionApi;
import ru.itmo.is.common.api.WriteOffReasonApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Purchase;
import ru.itmo.is.inventory.domain.WriteOff;
import ru.itmo.is.inventory.web.dto.AttentionItemResponse;
import ru.itmo.is.inventory.web.dto.HistoryEntryResponse;
import ru.itmo.is.inventory.web.dto.RepairRecommendationResponse;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.rent.domain.Rent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Mapping for inventory extras: history, attention, repair recommendation (PLAYBOOK §14.5). */
@Component
public class InventoryExtrasMapper {

    public HistoryEntryResponse purchaseEntry(Purchase purchase) {
        return new HistoryEntryResponse(
                "PURCHASE",
                purchase.getDate() == null ? null : purchase.getDate().atStartOfDay(),
                purchase.getSource(),
                money(purchase.getPrice()),
                purchase.getId());
    }

    public HistoryEntryResponse rentEntry(Rent rent) {
        return new HistoryEntryResponse(
                "RENT",
                rent.getStartAt(),
                "Аренда #" + rent.getId(),
                null,
                rent.getId());
    }

    public HistoryEntryResponse repairEntry(RepairRequest request) {
        String description = request.getDescription() == null
                ? "Заявка на ремонт #" + request.getId()
                : request.getDescription();
        return new HistoryEntryResponse(
                "REPAIR",
                request.getCreatedAt(),
                description,
                money(request.getPrice()),
                request.getId());
    }

    public HistoryEntryResponse writeOffEntry(WriteOff writeOff) {
        String description = writeOff.getReason() == null
                ? null
                : EnumBridge.toApi(writeOff.getReason(), WriteOffReasonApi.class).name();
        return new HistoryEntryResponse(
                "WRITE_OFF",
                writeOff.getDate() == null ? null : writeOff.getDate().atStartOfDay(),
                description,
                null,
                writeOff.getId());
    }

    public AttentionItemResponse toAttention(Inventory inventory, String typeName,
                                             Long spotId, String spotAddress) {
        InventoryConditionApi condition = inventory.getCondition() == null
                ? InventoryConditionApi.GOOD
                : EnumBridge.toApi(inventory.getCondition(), InventoryConditionApi.class);
        return new AttentionItemResponse(
                inventory.getId(),
                typeName,
                inventory.getSize(),
                spotId,
                spotAddress,
                EnumBridge.toApi(inventory.getState(), InventoryStateApi.class),
                condition,
                inventory.getBookingPercent(),
                attentionReason(inventory));
    }

    public RepairRecommendationResponse toRepairRecommendation(long inventoryId,
                                                               RepairActionApi action,
                                                               BigDecimal repairCost,
                                                               BigDecimal newItemPrice,
                                                               Integer remainingDurabilityDays,
                                                               List<String> reasons) {
        return new RepairRecommendationResponse(inventoryId, action, repairCost,
                newItemPrice, remainingDurabilityDays, List.copyOf(reasons));
    }

    public static BigDecimal money(Float value) {
        return value == null
                ? null
                : BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private static String attentionReason(Inventory inventory) {
        List<String> reasons = new ArrayList<>(4);
        if (inventory.getCondition() == InventoryConditionDb.damaged) {
            reasons.add("DAMAGED");
        }
        if (inventory.getState() == InventoryStateDb.needs_repair) {
            reasons.add("NEEDS_REPAIR");
        } else if (inventory.getState() == InventoryStateDb.in_repair) {
            reasons.add("IN_REPAIR");
        }
        if (inventory.getBookingPercent() != null && inventory.getBookingPercent() >= 70f) {
            reasons.add("HIGH_WEAR");
        }
        return String.join(",", reasons);
    }
}