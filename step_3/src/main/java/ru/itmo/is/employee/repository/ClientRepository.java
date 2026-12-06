package ru.itmo.is.employee.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.employee.domain.Client;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<Client> findByRefreshTokenHash(String hash);

    List<Client> findAllByIdIn(Collection<Long> ids);

    @Query("select c from Client c")
    List<Client> findAllPage(Pageable pageable);

    @Query("""
            select c from Client c
            where lower(c.name) like lower(concat('%', :search, '%'))
               or lower(c.email) like lower(concat('%', :search, '%'))
            """)
    List<Client> search(@Param("search") String search, Pageable pageable);

    @Query("""
            select count(c) from Client c
            where lower(c.name) like lower(concat('%', :search, '%'))
               or lower(c.email) like lower(concat('%', :search, '%'))
            """)
    long countSearch(@Param("search") String search);
}