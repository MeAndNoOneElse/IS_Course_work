package ru.itmo.is.booking.repository;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ru.itmo.is.booking.domain.Booking;
import ru.itmo.is.common.api.BookingStatusApi;
import ru.itmo.is.inventory.domain.InStock;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Предикаты GET /bookings и /bookings/my (PLAYBOOK §5.5.2, M-02, C-10). */
public final class BookingSpecifications {

    private BookingSpecifications() {
    }

    /** Текущее размещение предмета на точке через InStock (OQ-20). */
    public static Specification<Booking> spotIs(Long spotId) {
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

    public static Specification<Booking> clientIs(Long clientId) {
        return (root, query, criteriaBuilder) -> clientId == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("clientId"), clientId);
    }

    /** C-10: dateFrom/dateTo — пересечение интервалов брони и [date, date+1d). */
    public static Specification<Booking> overlapsDates(LocalDate dateFrom, LocalDate dateTo) {
        return (root, query, criteriaBuilder) -> {
            if (dateFrom == null && dateTo == null) {
                return criteriaBuilder.conjunction();
            }
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>(2);
            if (dateFrom != null) {
                predicates.add(criteriaBuilder.greaterThan(
                        root.<LocalDateTime>get("bookingEnd"), dateFrom.atStartOfDay()));
            }
            if (dateTo != null) {
                predicates.add(criteriaBuilder.lessThan(
                        root.<LocalDateTime>get("bookingStart"), dateTo.plusDays(1).atStartOfDay()));
            }
            return criteriaBuilder.and(predicates.toArray(
                    new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    /** Бизнес-время — SQL CURRENT_TIMESTAMP (M-18). */
    public static Specification<Booking> statusIs(BookingStatusApi status) {
        return (root, query, criteriaBuilder) -> {
            if (status == null) {
                return criteriaBuilder.conjunction();
            }
            var now = criteriaBuilder.currentTimestamp().as(LocalDateTime.class);
            return switch (status) {
                case UPCOMING -> criteriaBuilder.greaterThan(
                        root.<LocalDateTime>get("bookingStart"), now);
                case ACTIVE -> criteriaBuilder.and(
                        criteriaBuilder.lessThanOrEqualTo(
                                root.<LocalDateTime>get("bookingStart"), now),
                        criteriaBuilder.greaterThan(
                                root.<LocalDateTime>get("bookingEnd"), now));
                case FINISHED -> criteriaBuilder.lessThanOrEqualTo(
                        root.<LocalDateTime>get("bookingEnd"), now);
            };
        };
    }
}