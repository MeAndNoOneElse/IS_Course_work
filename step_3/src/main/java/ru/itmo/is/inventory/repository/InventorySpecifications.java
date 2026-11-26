package ru.itmo.is.inventory.repository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.Inventory;

import java.util.Locale;

/** Предикаты GET /inventory (PLAYBOOK §9/M4, OQ-6). */
public final class InventorySpecifications {

    private InventorySpecifications() {
    }

    /** Предмет числится на точке через текущее размещение (InStock). */
    public static Specification<Inventory> spotIs(Long spotId) {
        return (root, query, criteriaBuilder) -> {
            if (spotId == null) {
                return criteriaBuilder.conjunction();
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<InStock> inStock = subquery.from(InStock.class);
            subquery.select(criteriaBuilder.literal(1L));
            subquery.where(
                    criteriaBuilder.equal(inStock.get("id").get("inventoryId"), root.get("id")),
                    criteriaBuilder.equal(inStock.get("id").get("spotId"), spotId));
            return criteriaBuilder.exists(subquery);
        };
    }

    public static Specification<Inventory> typeIs(Long typeId) {
        return (root, query, criteriaBuilder) -> typeId == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("typeId"), typeId);
    }

    public static Specification<Inventory> sizeIs(Float itemSize) {
        return (root, query, criteriaBuilder) -> itemSize == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("size"), itemSize);
    }

    public static Specification<Inventory> stateIs(InventoryStateDb state) {
        return (root, query, criteriaBuilder) -> state == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("state"), state);
    }

    public static Specification<Inventory> conditionIs(InventoryConditionDb condition) {
        return (root, query, criteriaBuilder) -> condition == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("condition"), condition);
    }

    /** OQ-6: поиск по InventoryType.Name через EXISTS + ILIKE. */
    public static Specification<Inventory> searchTypeName(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<InventoryType> type = subquery.from(InventoryType.class);
            subquery.select(criteriaBuilder.literal(1L));
            subquery.where(
                    criteriaBuilder.equal(type.get("id"), root.get("typeId")),
                    criteriaBuilder.like(
                            criteriaBuilder.lower(type.get("name")),
                            "%" + search.toLowerCase(Locale.ROOT) + "%"));
            return criteriaBuilder.exists(subquery);
        };
    }
}