package ru.itmo.is.repair.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.RequestStatusApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.web.dto.RepairRequestResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Маппер заявки на ремонт (shared contract M1, C-02). */
@Component
public class RepairMapper {

    public RepairRequestResponse toResponse(RepairRequest request,
                                            String typeName,
                                            Float size,
                                            Long spotId,
                                            String repairCenterAddress) {
        BigDecimal price = request.getPrice() == null
                ? null
                : BigDecimal.valueOf(request.getPrice()).setScale(2, RoundingMode.HALF_UP);
        return new RepairRequestResponse(
                request.getId(),
                request.getInventoryId(),
                typeName,
                size,
                spotId,
                request.getRepairCenterId(),
                repairCenterAddress,
                price,
                EnumBridge.toApi(request.getStatus(), RequestStatusApi.class),
                request.getDescription(),
                request.getCreatedAt(),
                request.getCompletedAt());
    }

    public RepairRequestResponse toResponse(RepairRequest request) {
        return toResponse(request, null, null, null, null);
    }
}