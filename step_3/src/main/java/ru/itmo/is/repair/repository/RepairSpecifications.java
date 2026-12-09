package ru.itmo.is.repair.repository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ru.itmo.is.common.api.RequestStatusApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.repair.domain.RepairRequest;

/** Предикаты GET /repair-requests (PLAYBOOK §9/M6, M-02R). */
public final class RepairSpecifications {

    private RepairSpecifications() {
    }

    public static Specification<RepairRequest> statusIs(RequestStatusApi status) {
        return (root, query, criteriaBuilder) -> status == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("status"),
                        EnumBridge.toDb(status, RequestStatusDb.class));
    }

    /** Текущее размещение предмета на точке через InStock. */
    public static Specification<RepairRequest> onSpot(Long spotId) {
        return (root, query, criteriaBuilder) -> {
            if (spotId == null) {
                return criteriaBuilder.conjunction();
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<InStock> inStock = subquery.from(InStock.class);
            subquery.select(criteriaBuilder.literal(1L));
            subquery.where(
                    criteriaBuilder.equal(inStock.get("id").get("inventoryId"), root.get("inventoryId")),
                    criteriaBuilder.equal(inStock.get("id").get("spotId"), spotId));
            return criteriaBuilder.exists(subquery);
        };
    }
}