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

/** FR-ANL-7: transfer advice (PLAYBOOK §14.9, OI-P1-7). */
@Service
public class TransferAdviceService {

    private final AnalyticsRepository analyticsRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final DbClock dbClock;

    public TransferAdviceService(AnalyticsRepository analyticsRepository,
                                 InventoryTypeRepository inventoryTypeRepository,
                                 DbClock dbClock) {
        this.analyticsRepository = analyticsRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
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

                    result.add(new TransferAdviceResponse(
                            sender,
                            recipient,
                            pair.typeId(),
                            typeNames.get(pair.typeId()),
                            pair.size(),
                            amount,
                            null,
                            null,
                            true,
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

    private record PairKey(Long typeId, Float size) {
    }
}