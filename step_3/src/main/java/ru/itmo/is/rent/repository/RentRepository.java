package ru.itmo.is.rent.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.rent.domain.Rent;

import java.util.List;
import java.util.Optional;

public interface RentRepository extends JpaRepository<Rent, Long> {

    Optional<Rent> findById(long id);

    boolean existsBySpotId(long spotId);

    List<Rent> findAllByInventoryId(long inventoryId);

    @Query(value = """
            SELECT r.* FROM rent r
            WHERE (:spotId IS NULL OR r.spotid = :spotId)
              AND (:clientId IS NULL OR r.clientid = :clientId)
              AND ( (:fCompleted = FALSE AND :fActive = FALSE AND :fOverdue = FALSE)
                 OR (:fCompleted = TRUE AND r.state = 'completed')
                 OR (:fActive    = TRUE AND r.state = 'active' AND r.startat + r.duration >= CURRENT_TIMESTAMP)
                 OR (:fOverdue   = TRUE AND r.state = 'active' AND r.startat + r.duration <  CURRENT_TIMESTAMP) )
            ORDER BY r.startat DESC, r.id DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM rent r
            WHERE (:spotId IS NULL OR r.spotid = :spotId)
              AND (:clientId IS NULL OR r.clientid = :clientId)
              AND ( (:fCompleted = FALSE AND :fActive = FALSE AND :fOverdue = FALSE)
                 OR (:fCompleted = TRUE AND r.state = 'completed')
                 OR (:fActive    = TRUE AND r.state = 'active' AND r.startat + r.duration >= CURRENT_TIMESTAMP)
                 OR (:fOverdue   = TRUE AND r.state = 'active' AND r.startat + r.duration <  CURRENT_TIMESTAMP) )
            """,
            nativeQuery = true)
    Page<Rent> search(@Param("spotId") Long spotId,
                      @Param("clientId") Long clientId,
                      @Param("fCompleted") boolean fCompleted,
                      @Param("fActive") boolean fActive,
                      @Param("fOverdue") boolean fOverdue,
                      Pageable pageable);
}