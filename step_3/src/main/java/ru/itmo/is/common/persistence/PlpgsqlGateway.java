package ru.itmo.is.common.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.HibernateException;
import org.hibernate.JDBCException;
import org.hibernate.Session;
import org.hibernate.jdbc.ReturningWork;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.error.PlpgsqlExceptionTranslator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Тонкая обёртка над pl/pgsql этапа 2 (PLAYBOOK §5.6, REQ §6.1).
 *
 * <p>Все вызовы выполняются через {@code Session.doReturningWork(...)} — на том же JDBC-соединении
 * и в той же транзакции, что и JPA-операции сервиса (REQ §3.3, S-3, D-22). Отдельный
 * {@code JdbcTemplate} для write-вызовов не используется (DEV-1).
 *
 * <p>{@code @Transactional(REQUIRED)} позволяет вызывать методы напрямую из тестов (C-09, D-35):
 * тестовый вызов открывает собственную транзакцию, а {@code RAISE} её откатывает.
 */
@Component
@Transactional(propagation = Propagation.REQUIRED)
public class PlpgsqlGateway {

    public record AvailableInventoryRow(long inventoryId,
                                        InventoryConditionDb condition,
                                        float bookingPercent,
                                        Float spotPrice) {
    }

    public record StockSummaryRow(long spotId, String spotAddress, long typeId,
                                  String typeName, float size, long availableCount) {
    }

    public record PurchaseIds(long inventoryId, long purchaseId) {
    }

    @PersistenceContext
    private EntityManager entityManager;

    private final PlpgsqlExceptionTranslator translator;

    public PlpgsqlGateway(PlpgsqlExceptionTranslator translator) {
        this.translator = translator;
    }

    public List<AvailableInventoryRow> getAvailableInventory(long spotId, long typeId, float size,
                                                              LocalDateTime start, LocalDateTime end) {
        return execute(connection -> {
            String sql = "SELECT inventory_id, condition, booking_percent, spot_price "
                    + "FROM get_available_inventory(?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, spotId);
                statement.setLong(2, typeId);
                statement.setFloat(3, size);
                statement.setTimestamp(4, Timestamp.valueOf(start));
                statement.setTimestamp(5, Timestamp.valueOf(end));
                try (ResultSet resultSet = statement.executeQuery()) {
                    List<AvailableInventoryRow> rows = new ArrayList<>();
                    while (resultSet.next()) {
                        String conditionText = resultSet.getString("condition");
                        InventoryConditionDb condition = conditionText == null
                                ? null
                                : InventoryConditionDb.valueOf(conditionText);
                        rows.add(new AvailableInventoryRow(
                                resultSet.getLong("inventory_id"),
                                condition,
                                resultSet.getFloat("booking_percent"),
                                resultSet.getObject("spot_price", Float.class)));
                    }
                    return rows;
                }
            }
        });
    }

    public List<StockSummaryRow> getAvailableStockSummary(Long spotId) {
        return execute(connection -> {
            String sql = "SELECT spot_id, spot_address, type_id, type_name, inventory_size, "
                    + "available_count FROM get_available_stock_summary(?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                if (spotId == null) {
                    statement.setNull(1, Types.BIGINT);
                } else {
                    statement.setLong(1, spotId);
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    List<StockSummaryRow> rows = new ArrayList<>();
                    while (resultSet.next()) {
                        rows.add(new StockSummaryRow(
                                resultSet.getLong("spot_id"),
                                resultSet.getString("spot_address"),
                                resultSet.getLong("type_id"),
                                resultSet.getString("type_name"),
                                resultSet.getFloat("inventory_size"),
                                resultSet.getLong("available_count")));
                    }
                    return rows;
                }
            }
        });
    }

    public long issueInventoryForRent(long clientId, long inventoryId, long employeeId,
                                      long spotId, Duration duration) {
        return execute(connection -> {
            String sql = "CALL issue_inventory_for_rent(?, ?, ?, ?, CAST(? AS interval))";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, clientId);
                statement.setLong(2, inventoryId);
                statement.setLong(3, employeeId);
                statement.setLong(4, spotId);
                statement.setString(5, duration.getSeconds() + " seconds");
                statement.execute();
            }
            return currval(connection, "rent");
        });
    }

    public void returnInventoryFromRent(long rentId, boolean damaged) {
        execute(connection -> {
            String sql = "CALL return_inventory_from_rent(?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, rentId);
                statement.setBoolean(2, damaged);
                statement.execute();
            }
            return null;
        });
    }

    public PurchaseIds registerInventoryPurchase(long typeId, float size, float bookingPercent,
                                                 float purchasePrice, String source,
                                                 Long spotId, Float rentalPrice) {
        return execute(connection -> {
            String sql = "CALL register_inventory_purchase(?, ?, ?, ?, ?, ?, ?, NULL, NULL)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, typeId);
                statement.setFloat(2, size);
                statement.setFloat(3, bookingPercent);
                statement.setFloat(4, purchasePrice);
                statement.setString(5, source);
                if (spotId == null) {
                    statement.setNull(6, Types.BIGINT);
                } else {
                    statement.setLong(6, spotId);
                }
                if (rentalPrice == null) {
                    statement.setNull(7, Types.REAL);
                } else {
                    statement.setFloat(7, rentalPrice);
                }
                statement.execute();
            }
            long inventoryId = currval(connection, "inventory");
            long purchaseId = currval(connection, "purchase");
            return new PurchaseIds(inventoryId, purchaseId);
        });
    }

    private static long currval(Connection connection, String table) throws SQLException {
        String sql = "SELECT currval(pg_get_serial_sequence('" + table + "', 'id'))";
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            if (!resultSet.next()) {
                throw new SQLException("currval не вернул значение для " + table);
            }
            return resultSet.getLong(1);
        }
    }

    private <T> T execute(ReturningWork<T> work) {
        try {
            return entityManager.unwrap(Session.class).doReturningWork(work);
        } catch (ru.itmo.is.common.error.ApiException apiException) {
            throw apiException;
        } catch (DataAccessException dataAccessException) {
            throw translator.translate(dataAccessException);
        } catch (JDBCException jdbcException) {
            throw translator.translate(new DataAccessResourceFailureException(
                    jdbcException.getMessage(), jdbcException.getSQLException()));
        } catch (HibernateException hibernateException) {
            SQLException sqlException = findSqlException(hibernateException);
            DataAccessResourceFailureException translated = sqlException != null
                    ? new DataAccessResourceFailureException(hibernateException.getMessage(), sqlException)
                    : new DataAccessResourceFailureException(hibernateException.getMessage(), hibernateException);
            throw translator.translate(translated);
        }
    }

    private static SQLException findSqlException(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            current = current.getCause();
        }
        return null;
    }
}