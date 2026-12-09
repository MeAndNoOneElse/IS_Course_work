package ru.itmo.is.employee.repository;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.employee.domain.Employee;

import java.util.Locale;

/** Filters for GET /employees (PLAYBOOK §14.3, M9). */
public final class EmployeeSpecifications {

    private EmployeeSpecifications() {
    }

    public static Specification<Employee> positionIs(EmployeePositionDb position) {
        return (root, query, criteriaBuilder) -> position == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("position"), position);
    }

    public static Specification<Employee> spotIs(Long spotId) {
        return (root, query, criteriaBuilder) -> spotId == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("rentalSpotId"), spotId);
    }

    /** Case-insensitive substring match over name and email; blank means no filter. */
    public static Specification<Employee> searchMatches(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }
            String pattern = "%" + search.toLowerCase(Locale.ROOT) + "%";
            Predicate byName = criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), pattern);
            Predicate byEmail = criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), pattern);
            return criteriaBuilder.or(byName, byEmail);
        };
    }
}