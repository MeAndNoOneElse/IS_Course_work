package ru.itmo.is.m1;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.InStockId;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.domain.PricingId;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.support.AbstractIntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §5.4 / M-05, §9-M1 п.6, Module M1.
 *
 * <p>{@code InStock} (PK {@code spotid, inventoryid}) и {@code Pricing}
 * (PK {@code inventoryid, spotid}, D-08): {@code findById} по обоим ключам, вставка/удаление,
 * all-args конструктор {@link PricingId}.
 */
@Transactional
class CompositeKeyIT extends AbstractIntegrationTest {

    @Autowired private InStockRepository inStocks;
    @Autowired private PricingRepository pricings;
    @Autowired private EntityManager entityManager;

    // Covers §5.4: InStock (spotid, inventoryid).
    @Test
    void inStockIsFoundByBothKeyParts() {
        assertThat(inStocks.findById(new InStockId(1L, 5L))).isPresent();
        assertThat(inStocks.findById(new InStockId(2L, 4L))).isPresent();
        assertThat(inStocks.findById(new InStockId(3L, 1L)))
                .as("нет размещения на третьей точке")
                .isEmpty();

        assertThat(inStocks.existsByIdSpotIdAndIdInventoryId(1L, 1L)).isTrue();
        assertThat(inStocks.countByIdInventoryId(6L)).isEqualTo(1L);
    }

    // Covers §5.4: InStock insert/delete.
    @Test
    void inStockCanBeInsertedAndDeleted() {
        InStock row = new InStock();
        row.setId(new InStockId(2L, 5L));
        inStocks.save(row);
        entityManager.flush();

        assertThat(inStocks.findById(new InStockId(2L, 5L))).isPresent();

        inStocks.deleteById(new InStockId(2L, 5L));
        entityManager.flush();

        assertThat(inStocks.findById(new InStockId(2L, 5L))).isEmpty();
    }

    // Covers §5.4 / M-05: PricingId(Long inventoryId, Long spotId) + findById.
    @Test
    void pricingIsFoundByCompositeKey() {
        PricingId id = new PricingId(5L, 1L);

        assertThat(pricings.findById(id)).isPresent();
        assertThat(pricings.findByIdInventoryIdAndIdSpotId(5L, 1L))
                .map(Pricing::getPrice)
                .contains(1500f);
        assertThat(pricings.findByIdInventoryIdAndIdSpotId(5L, 2L))
                .as("тарифа для точки 2 нет")
                .isEmpty();
    }

    // Covers §5.4 / M-05: Pricing insert/delete + batch-загрузка по inventoryId.
    @Test
    void pricingCanBeInsertedAndDeleted() {
        Pricing pricing = new Pricing();
        pricing.setId(new PricingId(5L, 2L));
        pricing.setPrice(1234.5f);
        pricings.save(pricing);
        entityManager.flush();

        assertThat(pricings.findById(new PricingId(5L, 2L)))
                .map(Pricing::getPrice)
                .contains(1234.5f);
        assertThat(pricings.findAllByIdInventoryIdIn(List.of(5L, 6L))).hasSize(3);

        pricings.deleteById(new PricingId(5L, 2L));
        entityManager.flush();

        assertThat(pricings.findById(new PricingId(5L, 2L))).isEmpty();
    }
}