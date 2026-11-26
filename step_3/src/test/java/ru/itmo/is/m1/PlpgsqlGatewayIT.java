package ru.itmo.is.m1;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.db.RentStateDb;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.domain.Purchase;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.inventory.repository.PurchaseRepository;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.support.AbstractIntegrationTest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers REQ §6.1 / PLAYBOOK §5.6 (C-09, D-35), §9-M1 п.7, Module M1.
 *
 * <p>Все 5 вызовов pl/pgsql выполняются <b>напрямую</b> из теста: gateway аннотирован
 * {@code @Transactional(REQUIRED)}, поэтому вызов открывает собственную транзакцию, а
 * {@code RAISE} её откатывает — тест продолжает работу. Ambient-транзакции нет (D-28).
 */
class PlpgsqlGatewayIT extends AbstractIntegrationTest {

    @Autowired private PlpgsqlGateway gateway;
    @Autowired private DbClock dbClock;
    @Autowired private RentRepository rents;
    @Autowired private InventoryRepository inventories;
    @Autowired private InStockRepository inStocks;
    @Autowired private PricingRepository pricings;
    @Autowired private PurchaseRepository purchases;

    // Covers FR-AVL-1, AC-AVL-1: inventory 2 доступен на now+3d, inventory 1 (rented) — нет.
    @Test
    void availableInventoryReturnsOnlyFreeItems() {
        LocalDateTime start = dbClock.now().plusDays(3);
        LocalDateTime end = start.plusHours(4);

        List<PlpgsqlGateway.AvailableInventoryRow> rows =
                gateway.getAvailableInventory(1L, 1L, 160f, start, end);

        assertThat(rows).extracting(PlpgsqlGateway.AvailableInventoryRow::inventoryId)
                .as("AC-AVL-1: inventory 2 (type 1, size 160) должен быть доступен")
                .contains(2L);

        var item = rows.stream()
                .filter(row -> row.inventoryId() == 2L)
                .findFirst()
                .orElseThrow();
        assertThat(item.condition()).isEqualTo(InventoryConditionDb.good);
        assertThat(item.bookingPercent()).isEqualTo(15f);
        assertThat(item.spotPrice()).as("Pricing(2, 1) = 1500.0").isEqualTo(1500f);

        List<PlpgsqlGateway.AvailableInventoryRow> size155 =
                gateway.getAvailableInventory(1L, 1L, 155f, start, end);
        assertThat(size155).extracting(PlpgsqlGateway.AvailableInventoryRow::inventoryId)
                .as("C-01R: inventory 1 в аренде и не должен попадать в выдачу")
                .contains(5L)
                .doesNotContain(1L);
    }

    // Covers §5.6 п.4 / M-04: spot_price nullable читается как null, а не 0.0.
    @Test
    void availableInventoryKeepsNullPriceWithoutPricing() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 161.0, 'available', 'good', 0.0) RETURNING id",
                Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);

        LocalDateTime start = dbClock.now().plusDays(3);
        List<PlpgsqlGateway.AvailableInventoryRow> rows =
                gateway.getAvailableInventory(1L, 1L, 161f, start, start.plusHours(4));

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).inventoryId()).isEqualTo(inventoryId);
        assertThat(rows.get(0).spotPrice())
                .as("M-04: отсутствие Pricing — это null, а не 0.0")
                .isNull();
    }

    // Covers FR-AVL-2, AC-AVL-4: без spotId — вся сеть, с spotId — только точка; C-01R.
    @Test
    void stockSummaryIsReturnedForNetworkAndSpot() {
        List<PlpgsqlGateway.StockSummaryRow> all = gateway.getAvailableStockSummary(null);
        assertThat(all).as("getAvailableStockSummary(null) не должен быть пустым").isNotEmpty();

        List<PlpgsqlGateway.StockSummaryRow> spotOne = gateway.getAvailableStockSummary(1L);
        assertThat(spotOne).isNotEmpty().allMatch(row -> row.spotId() == 1L);

        var row = spotOne.stream()
                .filter(item -> item.typeId() == 1L && item.size() == 155f)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет строки (spot 1, type 1, size 155)"));
        assertThat(row.availableCount())
                .as("C-01R: inventory 1 (rented) не учитывается, inventory 5 — учитывается")
                .isEqualTo(1L);
        assertThat(row.spotAddress()).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(row.typeName()).isEqualTo("Сноуборд жесткий");
    }

    // Covers FR-RNT-1 / §6.1 S-3 / C-01R: выдача выполняется на inventory 5, id — из currval.
    @Test
    void issueInventoryForRentCreatesRent() {
        long rentId = gateway.issueInventoryForRent(3L, 5L, 1L, 1L, Duration.ofHours(4));

        assertThat(rentId).as("id созданной аренды (currval)").isGreaterThan(2L);

        Rent rent = rents.findById(rentId).orElseThrow();
        assertThat(rent.getClientId()).isEqualTo(3L);
        assertThat(rent.getInventoryId()).isEqualTo(5L);
        assertThat(rent.getEmployeeId()).isEqualTo(1L);
        assertThat(rent.getSpotId()).isEqualTo(1L);
        assertThat(rent.getState()).isEqualTo(RentStateDb.active);
        assertThat(rent.getDuration()).isEqualTo(Duration.ofHours(4));
        assertThat(rent.getStartAt()).as("StartAt из CURRENT_TIMESTAMP БД").isNotNull();

        assertThat(inventories.findById(5L).orElseThrow().getState())
                .as("после выдачи предмет переходит в rented")
                .isEqualTo(InventoryStateDb.rented);
    }

    // Covers §7.3 (строка 5): выдача предмета в аренде → INVENTORY_NOT_AVAILABLE.
    @Test
    void issueAlreadyRentedInventoryFails() {
        assertThatThrownBy(() -> gateway.issueInventoryForRent(3L, 1L, 1L, 1L, Duration.ofHours(4)))
                .as("C-01R: inventory 1 находится в аренде")
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo(ErrorCode.INVENTORY_NOT_AVAILABLE));
    }

    // Covers FR-RNT-5: процедура закрывает аренду и освобождает предмет.
    @Test
    void returnInventoryClosesRent() {
        gateway.returnInventoryFromRent(1L, false);

        assertThat(rents.findById(1L).orElseThrow().getState()).isEqualTo(RentStateDb.completed);
        assertThat(inventories.findById(1L).orElseThrow().getState())
                .as("будущих броней нет → available")
                .isEqualTo(InventoryStateDb.available);
    }

    // Covers §7.3 (строка 1): повторный возврат → RENT_ALREADY_CLOSED.
    @Test
    void returnClosedRentFails() {
        gateway.returnInventoryFromRent(1L, false);

        assertThatThrownBy(() -> gateway.returnInventoryFromRent(1L, false))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo(ErrorCode.RENT_ALREADY_CLOSED));
    }

    // Covers FR-INV-3 / §5.6: процедура создаёт Inventory + Purchase, InStock и Pricing.
    @Test
    void registerInventoryPurchaseCreatesInventoryPurchaseAndPlacement() {
        PlpgsqlGateway.PurchaseIds ids =
                gateway.registerInventoryPurchase(1L, 165f, 7.5f, 5000f, "TestSupplier", 1L, 1700f);

        assertThat(ids.inventoryId()).isPositive();
        assertThat(ids.purchaseId()).isPositive();

        Inventory inventory = inventories.findById(ids.inventoryId()).orElseThrow();
        assertThat(inventory.getTypeId()).isEqualTo(1L);
        assertThat(inventory.getSize()).isEqualTo(165f);
        assertThat(inventory.getState()).isEqualTo(InventoryStateDb.available);
        assertThat(inventory.getCondition()).isEqualTo(InventoryConditionDb.good);
        assertThat(inventory.getBookingPercent()).isEqualTo(7.5f);

        assertThat(inStocks.existsByIdSpotIdAndIdInventoryId(1L, ids.inventoryId())).isTrue();
        Pricing pricing = pricings.findByIdInventoryIdAndIdSpotId(ids.inventoryId(), 1L).orElseThrow();
        assertThat(pricing.getPrice()).isEqualTo(1700f);

        Purchase purchase = purchases.findById(ids.purchaseId()).orElseThrow();
        assertThat(purchase.getInventoryId()).isEqualTo(ids.inventoryId());
        assertThat(purchase.getTypeId()).isEqualTo(1L);
        assertThat(purchase.getPrice()).isEqualTo(5000f);
        assertThat(purchase.getSource()).isEqualTo("TestSupplier");
        assertThat(purchase.getDate()).as("Purchase.Date DEFAULT CURRENT_DATE").isNotNull();
    }

    // Covers §5.6: без spotId/rentalPrice нет InStock и Pricing.
    @Test
    void registerInventoryPurchaseWithoutSpotSkipsPlacement() {
        PlpgsqlGateway.PurchaseIds ids =
                gateway.registerInventoryPurchase(2L, 180f, 0f, 2500f, "NoSpotSupplier", null, null);

        assertThat(ids.inventoryId()).isPositive();
        assertThat(inStocks.countByIdInventoryId(ids.inventoryId())).isZero();
        assertThat(pricings.findAllByIdInventoryIdIn(List.of(ids.inventoryId()))).isEmpty();
        assertThat(purchases.findById(ids.purchaseId())).isPresent();
    }
}