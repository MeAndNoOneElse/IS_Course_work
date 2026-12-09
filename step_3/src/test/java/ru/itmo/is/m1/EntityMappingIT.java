package ru.itmo.is.m1;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.booking.domain.Booking;
import ru.itmo.is.booking.repository.BookingRepository;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.catalog.repository.RepairCenterRepository;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.db.RentStateDb;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.inventory.repository.PurchaseRepository;
import ru.itmo.is.inventory.repository.WriteOffRepository;
import ru.itmo.is.notification.domain.AddressTo;
import ru.itmo.is.notification.domain.Notification;
import ru.itmo.is.notification.repository.AddressToRepository;
import ru.itmo.is.notification.repository.NotificationRepository;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.transfer.repository.PackageItemRepository;
import ru.itmo.is.transfer.repository.TransferRepository;

import java.util.Collection;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Covers PLAYBOOK §5.4 / §9-M1 п.3, Module M1.
 *
 * <p>Все 17 сущностей читаются на seed-фикстурах без исключений (проверяется корректность
 * {@code @Table}/{@code @Column}, в т.ч. {@code psswrd}, {@code startat}, {@code bookingpercent},
 * {@code rentalspot}, {@code type} и nullable {@code condition}). Entity-тест: {@code @Transactional}
 * допустим (M-07R).
 */
@Transactional
class EntityMappingIT extends AbstractIntegrationTest {

    @Autowired private ClientRepository clients;
    @Autowired private EmployeeRepository employees;
    @Autowired private RentalSpotRepository rentalSpots;
    @Autowired private InventoryTypeRepository inventoryTypes;
    @Autowired private RepairCenterRepository repairCenters;
    @Autowired private InventoryRepository inventories;
    @Autowired private InStockRepository inStocks;
    @Autowired private PricingRepository pricings;
    @Autowired private PurchaseRepository purchases;
    @Autowired private WriteOffRepository writeOffs;
    @Autowired private BookingRepository bookings;
    @Autowired private RentRepository rents;
    @Autowired private RepairRequestRepository repairRequests;
    @Autowired private TransferRepository transfers;
    @Autowired private PackageItemRepository packageItems;
    @Autowired private NotificationRepository notifications;
    @Autowired private AddressToRepository addressTos;
    @Autowired private EntityManager entityManager;

    // Covers §5.4: все 17 сущностей читаются через JPA на seed.
    @Test
    void allSeventeenEntitiesAreReadable() {
        assertReadable("Client", clients::findAll);
        assertReadable("Employee", employees::findAll);
        assertReadable("RentalSpot", rentalSpots::findAll);
        assertReadable("InventoryType", inventoryTypes::findAll);
        assertReadable("RepairCenter", repairCenters::findAll);
        assertReadable("Inventory", inventories::findAll);
        assertReadable("InStock", inStocks::findAll);
        assertReadable("Pricing", pricings::findAll);
        assertReadable("Purchase", purchases::findAll);
        assertReadable("WriteOff", writeOffs::findAll);
        assertReadable("Booking", bookings::findAll);
        assertReadable("Rent", rents::findAll);
        assertReadable("RepairRequest", repairRequests::findAll);
        assertReadable("Transfer", transfers::findAll);
        assertReadable("PackageItem", packageItems::findAll);
        assertReadable("Notification", notifications::findAll);
        assertReadable("AddressTo", addressTos::findAll);
    }

    // Covers §5.4, D-05 (`psswrd`), D-06 (`startat`), §5.1 (bookingpercent), D-07 (condition nullable).
    @Test
    void criticalColumnsAreMapped() {
        Client client = clients.findById(1L).orElseThrow();
        assertThat(client.getEmail()).isEqualTo("ivan.i@example.com");
        assertThat(client.getPassword()).as("колонка psswrd (D-05)")
                .startsWith("$2b$10$");
        assertThat(client.getRefreshTokenHash()).isNull();

        Employee cashier = employees.findById(1L).orElseThrow();
        assertThat(cashier.getName()).isEqualTo("Петр Васильев");
        assertThat(cashier.getPosition()).isEqualTo(EmployeePositionDb.cashier);
        assertThat(cashier.getRentalSpotId()).as("колонка rentalspot").isEqualTo(1L);
        assertThat(cashier.getEmail()).isEqualTo("cashier@demo.ru");
        assertThat(cashier.getPasswordHash()).isNotNull();

        InventoryType type = inventoryTypes.findById(1L).orElseThrow();
        assertThat(type.getName()).isNotBlank();

        RentalSpot spot = rentalSpots.findById(1L).orElseThrow();
        assertThat(spot.getAddress()).isEqualTo("ул. Горная, 15 (Курорт Альфа)");

        Inventory first = inventories.findById(1L).orElseThrow();
        assertThat(first.getTypeId()).as("колонка type").isEqualTo(1L);
        assertThat(first.getSize()).isEqualTo(155f);
        assertThat(first.getState()).isEqualTo(InventoryStateDb.rented);
        assertThat(first.getCondition()).isEqualTo(InventoryConditionDb.good);
        assertThat(first.getBookingPercent()).as("колонка bookingpercent").isEqualTo(10f);

        Inventory damaged = inventories.findById(4L).orElseThrow();
        assertThat(damaged.getCondition()).isEqualTo(InventoryConditionDb.damaged);
        assertThat(damaged.getState()).isEqualTo(InventoryStateDb.needs_repair);

        assertThat(inventories.findById(6L).orElseThrow().getTypeId()).isEqualTo(2L);

        Booking booking = bookings.findById(1L).orElseThrow();
        assertThat(booking.getClientId()).isEqualTo(2L);
        assertThat(booking.getInventoryId()).isEqualTo(2L);
        assertThat(booking.getBookingStart()).isNotNull();
        assertThat(booking.getBookingEnd()).isNotNull();
        assertThat(booking.getBookingPrice()).isEqualTo(1500f);

        Rent rent = rents.findById(1L).orElseThrow();
        assertThat(rent.getClientId()).isEqualTo(1L);
        assertThat(rent.getInventoryId()).isEqualTo(1L);
        assertThat(rent.getEmployeeId()).isEqualTo(1L);
        assertThat(rent.getSpotId()).isEqualTo(1L);
        assertThat(rent.getState()).isEqualTo(RentStateDb.active);
        assertThat(rent.getStartAt()).as("колонка startat (D-06)").isNotNull();

        RepairRequest repair = repairRequests.findById(1L).orElseThrow();
        assertThat(repair.getInventoryId()).isEqualTo(4L);
        assertThat(repair.getRepairCenterId()).isEqualTo(1L);
        assertThat(repair.getStatus()).isEqualTo(RequestStatusDb.pending);
        assertThat(repair.getPrice()).isEqualTo(0f);
        assertThat(repair.getDescription()).isNotBlank();
        assertThat(repair.getCreatedAt()).isNotNull();

        Notification notification = notifications.findById(1L).orElseThrow();
        assertThat(notification.getMessage()).isNotBlank();
        assertThat(notification.getCreatedAt()).isNotNull();
        assertThat(notification.getAddressedToEmployees()).isNull();

        AddressTo addressTo = addressTos.findById(1L).orElseThrow();
        assertThat(addressTo.getEmployeeId()).isEqualTo(2L);
        assertThat(addressTo.getNotificationId()).isEqualTo(1L);
        assertThat(addressTo.getReadAt()).isNull();
        // Флаг читается через HQL по имени поля: не зависит от того, как назван boolean-getter.
        Boolean isRead = entityManager
                .createQuery("select a.isRead from AddressTo a where a.id = 1", Boolean.class)
                .getSingleResult();
        assertThat(isRead).as("колонка isread").isFalse();
    }

    // Covers OQ-15 / §5.4: Inventory.condition nullable и читается как null (маппинг в GOOD — задача DTO).
    @Test
    void nullConditionIsReadAsNull() {
        entityManager.createNativeQuery("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "VALUES (1, 165.0, 'available', NULL, 0.0)").executeUpdate();
        long id = ((Number) entityManager.createNativeQuery(
                "SELECT currval(pg_get_serial_sequence('inventory', 'id'))").getSingleResult()).longValue();

        Inventory inventory = inventories.findById(id).orElseThrow();
        assertThat(inventory.getCondition()).isNull();
        assertThat(inventory.getState()).isEqualTo(InventoryStateDb.available);
    }

    private static void assertReadable(String entity, Supplier<? extends Collection<?>> query) {
        assertThatCode(query::get)
                .as("чтение %s через JPA не должно падать на seed-данных", entity)
                .doesNotThrowAnyException();
    }
}