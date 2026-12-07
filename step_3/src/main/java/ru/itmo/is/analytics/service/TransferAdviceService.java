package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.repository.AnalyticsRepository;
import ru.itmo.is.analytics.repository.AvailableStockRow;
import ru.itmo.is.analytics.repository.ForecastAggregateRow;
import ru.itmo.is.analytics.web.dto.TransferAdviceResponse;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.transfer.repository.TransferRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** FR-ANL-7: transfer advice (PLAYBOOK §14.9, OI-P1-7).
 *
 *  <p>fixes round-3 #15: в советах возвращаются {@code estimatedTransferCost}
 *  (средняя стоимость прошлых перевозок по маршруту) и {@code expectedRevenue}
 *  (прогнозный доход аренды перемещённых предметов: количество × средний тариф
 *  точки-получателя × средняя длительность аренды этой пары в истории);
 *  {@code profitable} = доход ≥ стоимости (при отсутствии оценок — true).</p>
 */
@Service
public class TransferAdviceService {

    /** Длительность аренды по умолчанию, если истории этой пары нет. */
    private static final double DEFAULT_RENT_HOURS = 4.0;

    private final AnalyticsRepository analyticsRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final TransferRepository transferRepository;
    private final PricingRepository pricingRepository;
    private final DbClock dbClock;

    public TransferAdviceService(AnalyticsRepository analyticsRepository,
                                 InventoryTypeRepository inventoryTypeRepository,
                                 TransferRepository transferRepository,
                                 PricingRepository pricingRepository,
                                 DbClock dbClock) {
        this.analyticsRepository = analyticsRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.transferRepository = transferRepository;
        this.pricingRepository = pricingRepository;
        this.dbClock = dbClock;
    }

    @Transactional(readOnly = true)
    public List<TransferAdviceResponse> transferAdvice(int horizonDays) {
        if (horizonDays < 1 || horizonDays > 30) {
            throw validationError("horizonDays", "Горизонт должен быть от 1 до 30 дней");
        }

        LocalDate from = dbClock.now().toLocalDate();
        LocalDate to = from.plusDays(horizonDays);

        Map<PairKey, Map<Long, Long>> demand = aggregateDemand(
                analyticsRepository.sumForecast(from, to, null));
        Map<PairKey, Map<Long, Long>> available = aggregateAvailable(
                analyticsRepository.availableStock());

        if (demand.isEmpty()) {
            return List.of();
        }

        Set<Long> typeIds = demand.keySet().stream()
                .map(PairKey::typeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = typeIds.isEmpty()
                ? Map.of()
                : inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                        .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        List<TransferAdviceResponse> result = new ArrayList<>();
        List<PairKey> pairs = demand.keySet().stream()
                .sorted(Comparator.comparing(PairKey::typeId).thenComparing(PairKey::size))
                .toList();

        // fixes round-3 #15: батч-запросы вместо N+1 внутри цикла.
        Map<String, BigDecimal> routePrices = transferRepository.averageRoutePrices().stream()
                .collect(Collectors.toMap(
                        r -> r[0] + ":" + r[1],
                        r -> toBigDecimal(r[2]),
                        (a, b) -> a));
        Map<String, Double> rentDurations = analyticsRepository.averageRentDurations().stream()
                .collect(Collectors.toMap(
                        r -> r[0] + ":" + r[1] + ":" + r[2],
                        r -> ((Number) r[3]).doubleValue(),
                        (a, b) -> a));
        // цены тарифов паре/точке через отдельный батч-запрос
        Map<String, BigDecimal> pairRateMap = pricingRepository.averagePairRates().stream()
                .collect(Collectors.toMap(
                        r -> r[0] + ":" + r[1] + ":" + r[2],
                        r -> toBigDecimal(r[3]),
                        (a, b) -> a));

        for (PairKey pair : pairs) {
            Map<Long, Long> demandBySpot = demand.getOrDefault(pair, Map.of());
            Map<Long, Long> availableBySpot = available.getOrDefault(pair, Map.of());

            Set<Long> spots = new TreeSet<>();
            spots.addAll(demandBySpot.keySet());
            spots.addAll(availableBySpot.keySet());

            Map<Long, Long> deficits = new HashMap<>();
            Map<Long, Long> surpluses = new HashMap<>();
            for (Long spotId : spots) {
                long demandAtSpot = demandBySpot.getOrDefault(spotId, 0L);
                long availableAtSpot = availableBySpot.getOrDefault(spotId, 0L);
                if (demandAtSpot > availableAtSpot) {
                    deficits.put(spotId, demandAtSpot - availableAtSpot);
                } else if (availableAtSpot > demandAtSpot) {
                    surpluses.put(spotId, availableAtSpot - demandAtSpot);
                }
            }

            for (Long recipient : new TreeSet<>(deficits.keySet())) {
                long remainingDeficit = deficits.get(recipient);
                while (remainingDeficit > 0) {
                    Long sender = chooseSender(surpluses, recipient);
                    if (sender == null) {
                        break;
                    }
                    long surplus = surpluses.get(sender);
                    long amount = Math.min(remainingDeficit, surplus);
                    if (amount <= 0) {
                        break;
                    }

                    surpluses.put(sender, surplus - amount);
                    remainingDeficit -= amount;
                    deficits.put(recipient, remainingDeficit);

                    BigDecimal estimatedCost = money(routePrices.get(
                            sender + ":" + recipient));
                    BigDecimal expectedRevenue =
                            expectedRevenue(amount, pair.typeId(), pair.size(), recipient,
                                    rentDurations, pairRateMap);

                    result.add(new TransferAdviceResponse(
                            sender,
                            recipient,
                            pair.typeId(),
                            typeNames.get(pair.typeId()),
                            pair.size(),
                            amount,
                            estimatedCost,
                            expectedRevenue,
                            profitable(estimatedCost, expectedRevenue),
                            "Дефицит на точке " + recipient
                                    + ": спрос " + demandBySpot.getOrDefault(recipient, 0L)
                                    + ", доступно " + availableBySpot.getOrDefault(recipient, 0L)
                                    + "; излишек на точке " + sender + ": " + surplus));
                }
            }
        }

        result.sort(Comparator.comparing(TransferAdviceResponse::typeId)
                .thenComparing(TransferAdviceResponse::size)
                .thenComparing(TransferAdviceResponse::recipientSpotId)
                .thenComparing(TransferAdviceResponse::senderSpotId));
        return result;
    }

    private static Map<PairKey, Map<Long, Long>> aggregateDemand(List<ForecastAggregateRow> rows) {
        Map<PairKey, Map<Long, Long>> result = new HashMap<>();
        for (ForecastAggregateRow row : rows) {
            if (row.getTypeId() == null || row.getSize() == null || row.getSpotId() == null) {
                continue;
            }
            PairKey key = new PairKey(row.getTypeId(), row.getSize());
            long amount = row.getAmount() == null ? 0L : row.getAmount();
            result.computeIfAbsent(key, ignored -> new HashMap<>())
                    .merge(row.getSpotId(), amount, Long::sum);
        }
        return result;
    }

    private static Map<PairKey, Map<Long, Long>> aggregateAvailable(List<AvailableStockRow> rows) {
        Map<PairKey, Map<Long, Long>> result = new HashMap<>();
        for (AvailableStockRow row : rows) {
            if (row.getTypeId() == null || row.getSize() == null || row.getSpotId() == null) {
                continue;
            }
            PairKey key = new PairKey(row.getTypeId(), row.getSize());
            result.computeIfAbsent(key, ignored -> new HashMap<>())
                    .merge(row.getSpotId(), row.getAvailable(), Long::sum);
        }
        return result;
    }

    private static Long chooseSender(Map<Long, Long> surpluses, long recipient) {
        Long bestSender = null;
        long bestSurplus = 0;
        for (Map.Entry<Long, Long> entry : surpluses.entrySet()) {
            if (entry.getKey() == recipient || entry.getValue() == null || entry.getValue() <= 0) {
                continue;
            }
            long surplus = entry.getValue();
            if (bestSender == null || surplus > bestSurplus
                    || (surplus == bestSurplus && entry.getKey() < bestSender)) {
                bestSender = entry.getKey();
                bestSurplus = surplus;
            }
        }
        return bestSender;
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    /** Средняя стоимость перевозки по маршруту из истории (null — истории нет). */
    private static BigDecimal money(java.math.BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal toBigDecimal(Object value) {
        return value == null ? null : new BigDecimal(((Number) value).toString());
    }

    /** Прогнозный доход: количество × тариф точки-получателя × средняя длительность аренды пары. */
    private BigDecimal expectedRevenue(long amount, Long typeId, Float size, Long recipientSpotId,
                                       Map<String, Double> rentDurations,
                                       Map<String, BigDecimal> pairRates) {
        BigDecimal rate = pairRates.get(typeId + ":" + size + ":" + recipientSpotId);
        Double rentHours = rentDurations.get(typeId + ":" + size + ":" + recipientSpotId);
        if (rate == null || rentHours == null) {
            return null;
        }
        return BigDecimal.valueOf(amount)
                .multiply(rate)
                .multiply(BigDecimal.valueOf(rentHours))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Доход ≥ стоимости перевозки → выгодно (без оценок — true). */
    private boolean profitable(BigDecimal estimatedCost, BigDecimal expectedRevenue) {
        if (expectedRevenue == null) {
            return true;
        }
        if (estimatedCost == null) {
            return expectedRevenue.signum() >= 0;
        }
        return expectedRevenue.compareTo(estimatedCost) >= 0;
    }

    private record PairKey(Long typeId, Float size) {
    }
}