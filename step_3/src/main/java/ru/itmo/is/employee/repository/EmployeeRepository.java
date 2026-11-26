package ru.itmo.is.employee.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.employee.domain.Employee;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmailIgnoreCaseAndPasswordHashIsNotNull(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<Employee> findByRefreshTokenHash(String hash);

    List<Employee> findAllByIdIn(Collection<Long> ids);
}