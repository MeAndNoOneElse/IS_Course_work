package ru.itmo.is.m1;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.db.RentStateDb;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.common.db.TransferStatusDb;
import ru.itmo.is.common.db.WriteOffReasonDb;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.WriteOff;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.WriteOffRepository;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.transfer.domain.Transfer;
import ru.itmo.is.transfer.repository.TransferRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers PLAYBOOK §5.2 (D-04), §9-M1 п.4, Module M1.
 *
 * <p>Для каждого из 7 enum-полей: JPA-запись допустимого значения → {@code flush} → native
 * {@code SELECT ...::text} (lower-case метка) → повторное чтение сущности. Недопустимое значение
 * проверяется <b>только</b> через raw JDBC (M-07), не через JPA.
 *
 * <p>Native SELECT выполняется через {@link EntityManager}, чтобы читать на том же соединении
 * и в той же транзакции, что и JPA-запись.
 */
@Transactional
class EnumPersistenceIT extends AbstractIntegrationTest {

    @Autowired private EntityManager entityManager;
    @Autowired private EmployeeRepository employees;
    @Autowired private InventoryRepository inventories;
    @Autowired private RentRepository rents;
    @Autowired private RepairRequestRepository repairRequests;
    @Autowired private TransferRepository transfers;
    @Autowired private WriteOffRepository writeOffs;

    // 1/7 — Employee.position
    @Test
    void employeePositionRoundTrip() {
        Employee employee = employees.findById(1L).orElseThrow();
        employee.setPosition(EmployeePositionDb.manager);
        employees.save(employee);
        entityManager.flush();

        assertThat(databaseEnumText("employee", "position", 1L)).isEqualTo("manager");

        entityManager.clear();
        assertThat(employees.findById(1L).orElseThrow().getPosition())
                .isEqualTo(EmployeePositionDb.manager);
    }

    // 2/7 — Inventory.state
    @Test
    void inventoryStateRoundTrip() {
        Inventory inventory = inventories.findById(2L).orElseThrow();
        inventory.setState(InventoryStateDb.in_transfer);
        inventories.save(inventory);
        entityManager.flush();

        assertThat(databaseEnumText("inventory", "state", 2L)).isEqualTo("in_transfer");

        entityManager.clear();
        assertThat(inventories.findById(2L).orElseThrow().getState())
                .isEqualTo(InventoryStateDb.in_transfer);
    }

    // 3/7 — Inventory.condition
    @Test
    void inventoryConditionRoundTrip() {
        Inventory inventory = inventories.findById(2L).orElseThrow();
        inventory.setCondition(InventoryConditionDb.worn);
        inventories.save(inventory);
        entityManager.flush();

        assertThat(databaseEnumText("inventory", "condition", 2L)).isEqualTo("worn");

        entityManager.clear();
        assertThat(inventories.findById(2L).orElseThrow().getCondition())
                .isEqualTo(InventoryConditionDb.worn);
    }

    // 4/7 — Rent.state
    @Test
    void rentStateRoundTrip() {
        Rent rent = rents.findById(2L).orElseThrow();
        rent.setState(RentStateDb.completed);
        rents.save(rent);
        entityManager.flush();

        assertThat(databaseEnumText("rent", "state", 2L)).isEqualTo("completed");

        entityManager.clear();
        assertThat(rents.findById(2L).orElseThrow().getState()).isEqualTo(RentStateDb.completed);
    }

    // 5/7 — RepairRequest.status
    @Test
    void repairRequestStatusRoundTrip() {
        RepairRequest request = repairRequests.findById(1L).orElseThrow();
        request.setStatus(RequestStatusDb.in_progress);
        repairRequests.save(request);
        entityManager.flush();

        assertThat(databaseEnumText("repairrequest", "status", 1L)).isEqualTo("in_progress");

        entityManager.clear();
        assertThat(repairRequests.findById(1L).orElseThrow().getStatus())
                .isEqualTo(RequestStatusDb.in_progress);
    }

    // 6/7 — Transfer.status
    @Test
    void transferStatusRoundTrip() {
        entityManager.createNativeQuery("INSERT INTO transfer (senderspotid, recipientspotid, price, status) "
                + "VALUES (1, 2, 0, 'created')").executeUpdate();
        long id = ((Number) entityManager.createNativeQuery(
                "SELECT currval(pg_get_serial_sequence('transfer', 'id'))").getSingleResult()).longValue();

        Transfer transfer = transfers.findById(id).orElseThrow();
        assertThat(transfer.getStatus()).isEqualTo(TransferStatusDb.created);

        transfer.setStatus(TransferStatusDb.in_transit);
        transfers.save(transfer);
        entityManager.flush();

        assertThat(databaseEnumText("transfer", "status", id)).isEqualTo("in_transit");

        entityManager.clear();
        assertThat(transfers.findById(id).orElseThrow().getStatus())
                .isEqualTo(TransferStatusDb.in_transit);
    }

    // 7/7 — WriteOff.reason
    @Test
    void writeOffReasonRoundTrip() {
        entityManager.createNativeQuery("INSERT INTO writeoff (inventoryid, exploitationduration, reason) "
                + "VALUES (NULL, NULL, 'over_worn')").executeUpdate();
        long id = ((Number) entityManager.createNativeQuery(
                "SELECT currval(pg_get_serial_sequence('writeoff', 'id'))").getSingleResult()).longValue();

        WriteOff writeOff = writeOffs.findById(id).orElseThrow();
        assertThat(writeOff.getReason()).isEqualTo(WriteOffReasonDb.over_worn);

        writeOff.setReason(WriteOffReasonDb.expired);
        writeOffs.save(writeOff);
        entityManager.flush();

        assertThat(databaseEnumText("writeoff", "reason", id)).isEqualTo("expired");

        entityManager.clear();
        assertThat(writeOffs.findById(id).orElseThrow().getReason())
                .isEqualTo(WriteOffReasonDb.expired);
    }

    // M-07: недопустимое значение PG ENUM отвергается БД — проверка только raw JDBC.
    @Test
    void invalidInventoryStateIsRejectedByDatabase() {
        assertThatThrownBy(() -> jdbc().update("UPDATE inventory SET state = 'bogus' WHERE id = 2"))
                .as("недопустимая метка inventory_state_enum должна приводить к ошибке БД")
                .isInstanceOf(DataAccessException.class);
    }

    // M-07: то же для другой enum-семьи.
    @Test
    void invalidEmployeePositionIsRejectedByDatabase() {
        assertThatThrownBy(() -> jdbc().update("UPDATE employee SET position = 'bogus' WHERE id = 1"))
                .as("недопустимая метка employee_position_enum должна приводить к ошибке БД")
                .isInstanceOf(DataAccessException.class);
    }

    private String databaseEnumText(String table, String column, long id) {
        Object value = entityManager
                .createNativeQuery("SELECT " + column + "::text FROM " + table + " WHERE id = " + id)
                .getSingleResult();
        return value == null ? null : value.toString();
    }
}