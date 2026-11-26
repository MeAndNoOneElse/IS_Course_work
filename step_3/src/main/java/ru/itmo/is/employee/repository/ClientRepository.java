package ru.itmo.is.employee.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.employee.domain.Client;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<Client> findByRefreshTokenHash(String hash);

    List<Client> findAllByIdIn(Collection<Long> ids);
}