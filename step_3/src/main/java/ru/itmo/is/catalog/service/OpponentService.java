package ru.itmo.is.catalog.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.Opponent;
import ru.itmo.is.catalog.domain.OpponentPrice;
import ru.itmo.is.catalog.mapper.OpponentMapper;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.OpponentPriceRepository;
import ru.itmo.is.catalog.repository.OpponentRepository;
import ru.itmo.is.catalog.web.dto.OpponentPriceRequest;
import ru.itmo.is.catalog.web.dto.OpponentPriceResponse;
import ru.itmo.is.catalog.web.dto.OpponentRequest;
import ru.itmo.is.catalog.web.dto.OpponentResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** FR-CAT-14 ... FR-CAT-19 (PLAYBOOK §19.4). */
@Service
public class OpponentService {

    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(Integer.MAX_VALUE);

    private final OpponentRepository opponentRepository;
    private final OpponentPriceRepository opponentPriceRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final OpponentMapper opponentMapper;

    public OpponentService(OpponentRepository opponentRepository,
                           OpponentPriceRepository opponentPriceRepository,
                           InventoryTypeRepository inventoryTypeRepository,
                           OpponentMapper opponentMapper) {
        this.opponentRepository = opponentRepository;
        this.opponentPriceRepository = opponentPriceRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.opponentMapper = opponentMapper;
    }

    @Transactional(readOnly = true)
    public List<OpponentResponse> list() {
        return opponentRepository.findAllByOrderByIdAsc().stream()
                .map(opponentMapper::toResponse)
                .toList();
    }

    @Transactional
    public OpponentResponse create(OpponentRequest request) {
        String orgName = normalize(request.orgName());
        String address = normalize(request.address());
        requireAnyField(orgName, address);

        Opponent opponent = new Opponent();
        opponent.setOrgName(orgName);
        opponent.setAddress(address);
        return opponentMapper.toResponse(opponentRepository.saveAndFlush(opponent));
    }

    @Transactional
    public OpponentResponse update(long id, OpponentRequest request) {
        Opponent opponent = findOpponent(id);
        String orgName = normalize(request.orgName());
        String address = normalize(request.address());
        requireAnyField(orgName, address);

        opponent.setOrgName(orgName);
        opponent.setAddress(address);
        return opponentMapper.toResponse(opponentRepository.saveAndFlush(opponent));
    }

    @Transactional
    public void delete(long id) {
        opponentRepository.delete(findOpponent(id));
    }

    @Transactional(readOnly = true)
    public List<OpponentPriceResponse> listPrices(long opponentId) {
        findOpponent(opponentId);
        return pricesOf(opponentId);
    }

    @Transactional
    public List<OpponentPriceResponse> replacePrices(long opponentId,
                                                     List<OpponentPriceRequest> prices) {
        findOpponent(opponentId);
        if (prices == null) {
            throw validationError("items", "Список цен обязателен");
        }

        Set<PriceKey> keys = new HashSet<>();
        for (int i = 0; i < prices.size(); i++) {
            OpponentPriceRequest item = prices.get(i);
            String prefix = "items[" + i + "]";
            if (item == null) {
                throw validationError(prefix, "Элемент списка обязателен");
            }
            if (item.inventoryTypeId() == null) {
                throw validationError(prefix + ".inventoryTypeId",
                        "Тип инвентаря обязателен");
            }
            if (!inventoryTypeRepository.existsById(item.inventoryTypeId())) {
                throw validationError(prefix + ".inventoryTypeId",
                        "Тип инвентаря не найден");
            }
            if (item.size() == null || item.size() <= 0f) {
                throw validationError(prefix + ".size", "Размер должен быть больше 0");
            }
            BigDecimal amount = item.amount();
            if (amount == null || amount.signum() < 0
                    || amount.stripTrailingZeros().scale() > 0
                    || amount.compareTo(MAX_AMOUNT) > 0) {
                throw validationError(prefix + ".amount",
                        "Цена должна быть целым числом от 0 до 2147483647");
            }
            PriceKey key = new PriceKey(item.inventoryTypeId(), item.size());
            if (!keys.add(key)) {
                throw validationError("items", "Дубликаты (inventoryTypeId, size) недопустимы");
            }
        }

        opponentPriceRepository.deleteByOpponentId(opponentId);
        opponentPriceRepository.flush();

        for (OpponentPriceRequest item : prices) {
            OpponentPrice price = new OpponentPrice();
            price.setOpponentId(opponentId);
            price.setInventoryTypeId(item.inventoryTypeId());
            price.setSize(item.size());
            price.setAmount(item.amount().intValueExact());
            opponentPriceRepository.save(price);
        }
        opponentPriceRepository.flush();

        return pricesOf(opponentId);
    }

    private List<OpponentPriceResponse> pricesOf(long opponentId) {
        return opponentPriceRepository.findAllByOpponentIdOrderByIdAsc(opponentId).stream()
                .map(opponentMapper::toPriceResponse)
                .toList();
    }

    private Opponent findOpponent(long id) {
        return opponentRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Конкурент не найден"));
    }

    private static void requireAnyField(String orgName, String address) {
        if (orgName == null && address == null) {
            throw validationError("body", "Хотя бы одно из полей orgName или address обязательно");
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    private record PriceKey(Long inventoryTypeId, Float size) {
    }
}