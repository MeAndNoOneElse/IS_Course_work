package ru.itmo.is.m1;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.common.db.WriteOffReasonDb;
import ru.itmo.is.inventory.domain.WriteOff;
import ru.itmo.is.inventory.repository.WriteOffRepository;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.support.AbstractIntegrationTest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §5.3 (M-12), §9-M1 п.5, Module M1.
 *
 * <p>Критерий приёмки неизменен: {@code Rent.duration == PT4H}, {@code InventoryType.durability}
 * для {@code INTERVAL '2 years'} — ровно 730 дней, {@code WriteOff.exploitationDuration}
 * читается как {@link Duration}.
 */
@Transactional
class IntervalMappingIT extends AbstractIntegrationTest {

    @Autowired private RentRepository rents;
    @Autowired private InventoryTypeRepository inventoryTypes;
    @Autowired private WriteOffRepository writeOffs;
    @Autowired private EntityManager entityManager;

    // Covers §5.3: INTERVAL '4 hours' ↔ Duration.ofHours(4).
    @Test
    void rentDurationIsMappedAsDuration() {
        Rent rent = rents.findById(1L).orElseThrow();

        assertThat(rent.getDuration()).isEqualTo(Duration.ofHours(4));
        assertThat(rent.getDuration().toHours()).isEqualTo(4L);
    }

    // Covers §5.3 / M-12: INTERVAL '2 years' → durabilityDays == 730 (жёстко).
    @Test
    void inventoryTypeDurabilityIsTwoYears() {
        InventoryType type = inventoryTypes.findById(1L).orElseThrow();

        assertThat(type.getDurability()).as("durability типа 1 (INTERVAL '2 years')").isNotNull();
        assertThat(type.getDurability().toDays())
                .as("InventoryType.durabilityDays должен быть равен 730")
                .isEqualTo(730L);
    }

    // Covers §5.3: WriteOff.exploitationDuration (nullable interval).
    @Test
    void writeOffExploitationDurationIsMapped() {
        entityManager.createNativeQuery("INSERT INTO writeoff (inventoryid, exploitationduration, reason) "
                + "VALUES (NULL, INTERVAL '30 days', 'over_worn')").executeUpdate();
        long id = ((Number) entityManager.createNativeQuery(
                "SELECT currval(pg_get_serial_sequence('writeoff', 'id'))").getSingleResult()).longValue();
        entityManager.clear();

        WriteOff writeOff = writeOffs.findById(id).orElseThrow();

        assertThat(writeOff.getExploitationDuration()).isEqualTo(Duration.ofDays(30));
        assertThat(writeOff.getReason()).isEqualTo(WriteOffReasonDb.over_worn);
    }

    // Covers §5.3: запись Duration в interval через JPA (round-trip).
    @Test
    void rentDurationIsWrittenAsInterval() {
        Rent rent = rents.findById(2L).orElseThrow();
        rent.setDuration(Duration.ofHours(6));
        rents.save(rent);
        entityManager.flush();

        Object rawValue = entityManager
                .createNativeQuery("SELECT duration::text FROM rent WHERE id = 2")
                .getSingleResult();
        assertThat(String.valueOf(rawValue)).contains("06:00:00");

        entityManager.clear();
        assertThat(rents.findById(2L).orElseThrow().getDuration()).isEqualTo(Duration.ofHours(6));
    }
}