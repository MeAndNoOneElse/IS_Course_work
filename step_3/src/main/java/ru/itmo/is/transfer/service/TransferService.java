package ru.itmo.is.transfer.service;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.api.TransferStatusApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.TransferStatusDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.InStockId;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.transfer.domain.PackageItem;
import ru.itmo.is.transfer.domain.Transfer;
import ru.itmo.is.transfer.mapper.TransferMapper;
import ru.itmo.is.transfer.repository.PackageItemRepository;
import ru.itmo.is.transfer.repository.TransferRepository;
import ru.itmo.is.transfer.web.dto.TransferCreateRequest;
import ru.itmo.is.transfer.web.dto.TransferItemResponse;
import ru.itmo.is.transfer.web.dto.TransferItemsRequest;
import ru.itmo.is.transfer.web.dto.TransferResponse;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** FR-TRF-1…FR-TRF-6 (PLAYBOOK §9/M7). */
@Service
public class TransferService {

    private final TransferRepository transferRepository;
    private final PackageItemRepository packageItemRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final RentalSpotRepository rentalSpotRepository;
    private final InStockRepository inStockRepository;
    private final TransferMapper transferMapper;
    private final AccessGuard accessGuard;

    public TransferService(TransferRepository transferRepository,
                           PackageItemRepository packageItemRepository,
                           InventoryRepository inventoryRepository,
                           InventoryTypeRepository inventoryTypeRepository,
                           RentalSpotRepository rentalSpotRepository,
                           InStockRepository inStockRepository,
                           TransferMapper transferMapper,
                           AccessGuard accessGuard) {
        this.transferRepository = transferRepository;
        this.packageItemRepository = packageItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.rentalSpotRepository = rentalSpotRepository;
        this.inStockRepository = inStockRepository;
        this.transferMapper = transferMapper;
        this.accessGuard = accessGuard;
    }

    /** FR-TRF-1. */
    @Transactional(readOnly = true)
    public PageResponse<TransferResponse> list(TransferStatusApi status, Long senderSpotId,
                                               Long recipientSpotId, Pageable pageable,
                                               AppPrincipal principal) {
        accessGuard.requireEmployeeSpot(principal);
        Specification<Transfer> specification = buildSpecification(
                status, senderSpotId, recipientSpotId, principal);
        Page<Transfer> page = transferRepository.findAll(specification, pageable);
        return mapPage(page);
    }

    /** FR-TRF-2. */
    @Transactional(readOnly = true)
    public TransferResponse get(long id, AppPrincipal principal) {
        Transfer transfer = findTransfer(id);
        requireParticipant(transfer, principal);
        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-3. */
    @Transactional
    public TransferResponse create(TransferCreateRequest request) {
        if (request.senderSpotId() == null || request.recipientSpotId() == null) {
            throw validationError("senderSpotId", "Обе точки обязательны");
        }
        if (request.price() == null || request.price() < 0f) {
            throw validationError("price", "Цена не может быть отрицательной");
        }
        if (Objects.equals(request.senderSpotId(), request.recipientSpotId())) {
            throw validationError("recipientSpotId", "Точки отправления и получения должны различаться");
        }
        if (!rentalSpotRepository.existsById(request.senderSpotId())) {
            throw validationError("senderSpotId", "Точка отправления не найдена");
        }
        if (!rentalSpotRepository.existsById(request.recipientSpotId())) {
            throw validationError("recipientSpotId", "Точка получения не найдена");
        }

        List<Long> inventoryIds = request.inventoryIds() == null
                ? List.of()
                : request.inventoryIds();
        if (inventoryIds.stream().anyMatch(Objects::isNull)) {
            throw validationError("inventoryIds", "inventoryIds не должен содержать null");
        }
        if (inventoryIds.size() != new HashSet<>(inventoryIds).size()) {
            throw validationError("inventoryIds", "inventoryIds не должен содержать дубликаты");
        }

        // Предпроверки упаковки до создания Transfer: ошибка не оставляет строк.
        for (Long inventoryId : inventoryIds) {
            if (!inventoryRepository.existsById(inventoryId)) {
                throw notFound("Инвентарь не найден");
            }
            if (packageItemRepository.existsByInventoryId(inventoryId)) {
                throw new ApiException(ErrorCode.INVENTORY_NOT_ON_SPOT,
                        "Инвентарь уже находится в посылке");
            }
            if (!inStockRepository.existsByIdSpotIdAndIdInventoryId(
                    request.senderSpotId(), inventoryId)) {
                throw new ApiException(ErrorCode.INVENTORY_NOT_ON_SPOT,
                        "Инвентарь отсутствует на точке отправителя");
            }
        }

        Transfer transfer = new Transfer();
        transfer.setSenderSpotId(request.senderSpotId());
        transfer.setRecipientSpotId(request.recipientSpotId());
        transfer.setPrice(request.price());
        transfer.setStatus(TransferStatusDb.created);
        transferRepository.saveAndFlush(transfer);

        for (Long inventoryId : inventoryIds) {
            PackageItem item = new PackageItem();
            item.setTransferId(transfer.getId());
            item.setInventoryId(inventoryId);
            packageItemRepository.save(item);
        }
        if (!inventoryIds.isEmpty()) {
            packageItemRepository.flush();
        }

        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-4. */
    @Transactional
    public TransferResponse addItems(long id, TransferItemsRequest request, AppPrincipal principal) {
        Transfer transfer = findTransfer(id);
        requireSender(transfer, principal);

        if (transfer.getStatus() != TransferStatusDb.created) {
            throw invalidState("Изменять можно только перевозку в статусе created");
        }

        List<Long> inventoryIds = request.inventoryIds();
        if (inventoryIds == null || inventoryIds.isEmpty()) {
            throw validationError("inventoryIds", "Список инвентаря обязателен");
        }

        for (Long inventoryId : inventoryIds) {
            if (inventoryId == null || !inventoryRepository.existsById(inventoryId)) {
                throw notFound("Инвентарь не найден");
            }
        }
        if (inventoryIds.size() != new HashSet<>(inventoryIds).size()) {
            throw validationError("inventoryIds", "inventoryIds не должен содержать дубликаты");
        }
        for (Long inventoryId : inventoryIds) {
            if (packageItemRepository.existsByTransferIdAndInventoryId(id, inventoryId)) {
                throw validationError("inventoryIds", "Инвентарь уже добавлен в эту посылку");
            }
        }
        for (Long inventoryId : inventoryIds) {
            if (packageItemRepository.existsByInventoryIdAndTransferIdNot(inventoryId, id)) {
                throw new ApiException(ErrorCode.INVENTORY_NOT_ON_SPOT,
                        "Инвентарь уже находится в другой посылке");
            }
        }
        for (Long inventoryId : inventoryIds) {
            if (!inStockRepository.existsByIdSpotIdAndIdInventoryId(
                    transfer.getSenderSpotId(), inventoryId)) {
                throw new ApiException(ErrorCode.INVENTORY_NOT_ON_SPOT,
                        "Инвентарь отсутствует на точке отправителя");
            }
        }

        for (Long inventoryId : inventoryIds) {
            PackageItem item = new PackageItem();
            item.setTransferId(transfer.getId());
            item.setInventoryId(inventoryId);
            packageItemRepository.save(item);
        }
        packageItemRepository.flush();

        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-5. */
    @Transactional
    public TransferResponse ship(long id, AppPrincipal principal) {
        Transfer transfer = findTransfer(id);
        requireSender(transfer, principal);

        if (transfer.getStatus() != TransferStatusDb.created) {
            throw invalidState("Отправить можно только перевозку в статусе created");
        }
        if (packageItemRepository.countByTransferId(id) == 0) {
            throw invalidState("Нельзя отправить пустую посылку");
        }

        transfer.setStatus(TransferStatusDb.in_transit);
        transferRepository.saveAndFlush(transfer);
        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-6. Статус меняется через JPA-сущность, чтобы сработал триггер. */
    @Transactional
    public TransferResponse deliver(long id, AppPrincipal principal) {
        Transfer transfer = findTransfer(id);
        requireRecipient(transfer, principal);

        if (transfer.getStatus() != TransferStatusDb.in_transit) {
            throw invalidState("Доставить можно только перевозку в статусе in_transit");
        }

        transfer.setStatus(TransferStatusDb.delivered);
        transferRepository.saveAndFlush(transfer);
        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-7. */
    @Transactional
    public TransferResponse removeItem(long transferId, long inventoryId, AppPrincipal principal) {
        Transfer transfer = findTransfer(transferId);
        requireSender(transfer, principal);

        if (transfer.getStatus() != TransferStatusDb.created) {
            throw invalidState("Удалять предметы можно только из перевозки в статусе created");
        }

        PackageItem packageItem = packageItemRepository
                .findByTransferIdAndInventoryId(transferId, inventoryId)
                .orElseThrow(() -> notFound("Предмет отсутствует в посылке"));
        packageItemRepository.delete(packageItem);
        packageItemRepository.flush();

        compensateItem(transfer.getSenderSpotId(), inventoryId);
        inventoryRepository.flush();

        return toResponse(transfer, loadContext(List.of(transfer)));
    }

    /** FR-TRF-8. */
    @Transactional
    public TransferResponse cancel(long transferId) {
        Transfer transfer = findTransfer(transferId);
        if (transfer.getStatus() != TransferStatusDb.created
                && transfer.getStatus() != TransferStatusDb.in_transit) {
            throw invalidState("Отменить можно только перевозку в статусе created или in_transit");
        }

        transfer.setStatus(TransferStatusDb.cancelled);
        transferRepository.saveAndFlush(transfer);

        for (PackageItem item : packageItemRepository.findAllByTransferId(transferId)) {
            compensateItem(transfer.getSenderSpotId(), item.getInventoryId());
        }
        inventoryRepository.flush();

        return toResponse(transfer, loadContext(List.of(transfer)));
    }
    private Specification<Transfer> buildSpecification(TransferStatusApi status, Long senderSpotId,
                                                        Long recipientSpotId, AppPrincipal principal) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"),
                        EnumBridge.toDb(status, TransferStatusDb.class)));
            }
            if (senderSpotId != null) {
                predicates.add(criteriaBuilder.equal(root.get("senderSpotId"), senderSpotId));
            }
            if (recipientSpotId != null) {
                predicates.add(criteriaBuilder.equal(root.get("recipientSpotId"), recipientSpotId));
            }
            if (principal.role() != UserRole.MANAGER) {
                Long spotId = principal.spotId();
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.equal(root.get("senderSpotId"), spotId),
                        criteriaBuilder.equal(root.get("recipientSpotId"), spotId)));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private PageResponse<TransferResponse> mapPage(Page<Transfer> page) {
        TransferContext context = loadContext(page.getContent());
        List<TransferResponse> items = page.getContent().stream()
                .map(transfer -> toResponse(transfer, context))
                .toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private TransferContext loadContext(List<Transfer> transfers) {
        Set<Long> transferIds = transfers.stream()
                .map(Transfer::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<PackageItem> packages = packageItemRepository.findAllByTransferIdIn(transferIds);
        Map<Long, List<PackageItem>> packagesByTransfer = packages.stream()
                .collect(Collectors.groupingBy(PackageItem::getTransferId));

        Set<Long> inventoryIds = packages.stream()
                .map(PackageItem::getInventoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Inventory> inventories = inventoryRepository.findAllByIdIn(inventoryIds).stream()
                .collect(Collectors.toMap(Inventory::getId, inventory -> inventory));

        Set<Long> typeIds = inventories.values().stream()
                .map(Inventory::getTypeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName));

        Set<Long> spotIds = transfers.stream()
                .flatMap(transfer -> Stream.of(transfer.getSenderSpotId(), transfer.getRecipientSpotId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> spotAddresses = rentalSpotRepository.findAllByIdIn(spotIds).stream()
                .collect(Collectors.toMap(RentalSpot::getId, RentalSpot::getAddress));

        return new TransferContext(packagesByTransfer, inventories, typeNames, spotAddresses);
    }

    private TransferResponse toResponse(Transfer transfer, TransferContext context) {
        List<TransferItemResponse> items = context.packagesByTransfer()
                .getOrDefault(transfer.getId(), List.of())
                .stream()
                .map(item -> {
                    Inventory inventory = context.inventories().get(item.getInventoryId());
                    String typeName = inventory == null || inventory.getTypeId() == null
                            ? null
                            : context.typeNames().get(inventory.getTypeId());
                    return new TransferItemResponse(
                            item.getInventoryId(),
                            typeName,
                            inventory == null ? null : inventory.getSize());
                })
                .toList();
        return transferMapper.toResponse(
                transfer,
                context.spotAddresses().get(transfer.getSenderSpotId()),
                context.spotAddresses().get(transfer.getRecipientSpotId()),
                items);
    }

    private void compensateItem(long senderSpotId, long inventoryId) {
        if (!inStockRepository.existsByIdSpotIdAndIdInventoryId(senderSpotId, inventoryId)) {
            InStock inStock = new InStock();
            inStock.setId(new InStockId(senderSpotId, inventoryId));
            inStockRepository.save(inStock);
        }
        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> notFound("Инвентарь не найден"));
        inventory.setState(InventoryStateDb.available);
        inventoryRepository.save(inventory);
    }
    private Transfer findTransfer(long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> notFound("Перевозка не найдена"));
    }

    private void requireSender(Transfer transfer, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        if (principal.spotId() == null
                || !principal.spotId().equals(transfer.getSenderSpotId())) {
            throw forbidden();
        }
    }

    private void requireRecipient(Transfer transfer, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        if (principal.spotId() == null
                || !principal.spotId().equals(transfer.getRecipientSpotId())) {
            throw forbidden();
        }
    }

    private void requireParticipant(Transfer transfer, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        Long spotId = principal.spotId();
        if (spotId == null
                || (!spotId.equals(transfer.getSenderSpotId())
                && !spotId.equals(transfer.getRecipientSpotId()))) {
            throw forbidden();
        }
    }

    private static ApiException forbidden() {
        return new ApiException(ErrorCode.FORBIDDEN, "Перевозка не относится к точке сотрудника");
    }

    private static ApiException invalidState(String detail) {
        return new ApiException(ErrorCode.TRANSFER_INVALID_STATE, detail);
    }

    private static ApiException notFound(String detail) {
        return new ApiException(ErrorCode.NOT_FOUND, detail);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    private record TransferContext(Map<Long, List<PackageItem>> packagesByTransfer,
                                   Map<Long, Inventory> inventories,
                                   Map<Long, String> typeNames,
                                   Map<Long, String> spotAddresses) {
    }
}