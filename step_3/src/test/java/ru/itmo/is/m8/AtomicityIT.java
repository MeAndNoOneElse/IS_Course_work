package ru.itmo.is.m8;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

/**
 * Covers AC-CROSS-6, PLAYBOOK §9/M8 (M-15), Module M8.
 *
 * <p>Сбой <b>второго</b> вызова {@link PlpgsqlGateway#registerInventoryPurchase} откатывает
 * первый: вся операция записи — одна транзакция (REQ §3.3, DEV-1), поэтому созданные первым
 * вызовом {@code Inventory}/{@code Purchase}/{@code InStock}/{@code Pricing} исчезают.
 */
class AtomicityIT extends AbstractIntegrationTest {

    @MockitoSpyBean
    private PlpgsqlGateway plpgsqlGateway;

    // Covers AC-CROSS-6 / M-15.
    @Test
    void failureOnSecondItemRollsBackFirst() {
        AtomicInteger calls = new AtomicInteger();
        doAnswer(invocation -> {
            if (calls.incrementAndGet() == 1) {
                return invocation.callRealMethod();
            }
            throw new IllegalStateException("boom");
        }).when(plpgsqlGateway).registerInventoryPurchase(
                ArgumentMatchers.anyLong(),
                ArgumentMatchers.anyFloat(),
                ArgumentMatchers.anyFloat(),
                ArgumentMatchers.anyFloat(),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.<Long>any(),
                ArgumentMatchers.<Float>any());

        long inventoryBefore = count("SELECT COUNT(*) FROM inventory");
        long purchaseBefore = count("SELECT COUNT(*) FROM purchase");
        long inStockBefore = count("SELECT COUNT(*) FROM instock");
        long pricingBefore = count("SELECT COUNT(*) FROM pricing");

        var response = api().withToken(manager()).post("/inventory/purchases",
                Map.of("items", List.of(item(190.0), item(191.0))), 500);

        ProblemAssertions.problem(response, 500, "INTERNAL_ERROR");

        assertThat(count("SELECT COUNT(*) FROM inventory"))
                .as("AC-CROSS-6: Inventory первого вызова откатился")
                .isEqualTo(inventoryBefore);
        assertThat(count("SELECT COUNT(*) FROM purchase"))
                .as("Purchase первого вызова откатился")
                .isEqualTo(purchaseBefore);
        assertThat(count("SELECT COUNT(*) FROM instock")).isEqualTo(inStockBefore);
        assertThat(count("SELECT COUNT(*) FROM pricing")).isEqualTo(pricingBefore);
        assertThat(count("SELECT COUNT(*) FROM inventory WHERE size IN (190.0, 191.0)"))
                .as("ни один предмет не создан")
                .isZero();
    }

    // Covers AC-CROSS-6: успешный запрос без сбоя по-прежнему создаёт оба предмета
    // (spy сбрасывается между тестами и не ломает штатное поведение).
    @Test
    void successfulPurchaseStillWorksWithSpyPresent() {
        var response = api().withToken(manager()).post("/inventory/purchases",
                Map.of("items", List.of(item(190.0), item(191.0))), 201);

        assertThat(response.getBody()).contains("inventoryId");
        assertThat(count("SELECT COUNT(*) FROM inventory WHERE size IN (190.0, 191.0)"))
                .isEqualTo(2L);
    }

    private static Map<String, Object> item(double size) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", 1L);
        item.put("size", size);
        item.put("bookingPercent", 0.0);
        item.put("purchasePrice", 500.0);
        item.put("source", "AtomicityIT");
        item.put("spotId", 1L);
        item.put("rentalPrice", 1000.0);
        return item;
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}