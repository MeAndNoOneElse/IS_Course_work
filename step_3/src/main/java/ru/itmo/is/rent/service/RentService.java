package ru.itmo.is.rent.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.api.InventoryStateApi;
import ru.itmo.is.common.api.RentStateApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.db.RentStateDb;
import ru.itmo.is.common.db.RequestStatusDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.mapper.RentMapper;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.rent.web.dto.RentCreateRequest;
import ru.itmo.is.rent.web.dto.RentResponse;
import ru.itmo.is.rent.web.dto.ReturnRequest;
import ru.itmo.is.rent.web.dto.ReturnResponse;
import ru.itmo.is.repair.domain.RepairRequest;
import ru.itmo.is.repair.repository.RepairRequestRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-RNT-1…FR-RNT-5 (PLAYBOOK §9/M6). */
@Service
public class RentService {

    private final RentRepository rentRepository;
    private final ClientRepository clientRepository;
    private final EmployeeRepository employeeRepository;
    private final InventoryRepository inventoryRepository;
    private final PricingRepository pricingRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final RentalSpotRepository rentalSpotRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final PlpgsqlGateway plpgsqlGateway;
    private final RentMapper rentMapper;
    private final DbClock dbClock;
    private final AccessGuard accessGuard;

    @PersistenceContext
    private EntityManager entityManager;

    public RentService(RentRepository rentRepository,
                       ClientRepository clientRepository,
                       EmployeeRepository employeeRepository,
                       InventoryRepository inventoryRepository,
                       PricingRepository pricingRepository,
                       InventoryTypeRepository inventoryTypeRepository,
                       RentalSpotRepository rentalSpotRepository,
                       RepairRequestRepository repairRequestRepository,
                       PlpgsqlGateway plpgsqlGateway,
                       RentMapper rentMapper,
                       DbClock dbClock,
                       AccessGuard accessGuard) {
        this.rentRepository = rentRepository;
        this.clientRepository = clientRepository;
        this.employeeRepository = employeeRepository;
        this.inventoryRepository = inventoryRepository;
        this.pricingRepository = pricingRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.rentalSpotRepository = rentalSpotRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.plpgsqlGateway = plpgsqlGateway;
        this.rentMapper = rentMapper;
        this.dbClock = dbClock;
        this.accessGuard = accessGuard;
    }

    /** FR-RNT-1: выдача целиком через pl/pgsql. */
    @Transactional
    public RentResponse issue(RentCreateRequest request, AppPrincipal principal) {
        if (!clientRepository.existsById(request.clientId())) {
            throw notFound("Клиент не найден");
        }
        if (!inventoryRepository.existsById(request.inventoryId())) {
            throw notFound("Инвентарь не найден");
        }
        if (!rentalSpotRepository.existsById(request.spotId())) {
            throw notFound("Точка проката не найдена");
        }
        accessGuard.requireSameSpot(principal, request.spotId());

        long rentId = plpgsqlGateway.issueInventoryForRent(
                request.clientId(),
                request.inventoryId(),
                principal.id(),
                request.spotId(),
                Duration.ofHours(request.durationHours()));

        Rent rent = rentRepository.findById(rentId)
                .orElseThrow(() -> new ApiException(ErrorCode.INTERNAL_ERROR,
                        "Не удалось прочитать созданную аренду"));
        RentContext context = loadContext(List.of(rent));
        return toResponse(rent, context, dbClock.now());
    }

    /** FR-RNT-2. */
    @Transactional(readOnly = true)
    public PageResponse<RentResponse> list(Long spotId, RentStateApi state, Long clientId,
                                           String clientLike, Pageable pageable,
                                           AppPrincipal principal) {
        Long effectiveSpotId = accessGuard.effectiveSpotFilter(principal, spotId);
        Page<Rent> page = rentRepository.search(
                effectiveSpotId,
                clientId,
                clientLike,
                state == RentStateApi.COMPLETED,
                state == RentStateApi.ACTIVE,
                state == RentStateApi.OVERDUE,
                pageable);
        return mapPage(page);
    }

    /** FR-RNT-3. */
    @Transactional(readOnly = true)
    public PageResponse<RentResponse> my(RentStateApi state, Pageable pageable,
                                         AppPrincipal principal) {
        Page<Rent> page = rentRepository.search(
                null,
                principal.id(),
                null,
                state == RentStateApi.COMPLETED,
                state == RentStateApi.ACTIVE,
                state == RentStateApi.OVERDUE,
                pageable);
        return mapPage(page);
    }

    /** FR-RNT-4. */
    @Transactional(readOnly = true)
    public RentResponse get(long id, AppPrincipal principal) {
        Rent rent = findRent(id);
        checkReadAccess(rent, principal);
        RentContext context = loadContext(List.of(rent));
        return toResponse(rent, context, dbClock.now());
    }

    /** FR-RNT-5 + компенсация №4. */
    @Transactional
    public ReturnResponse returnInventory(long id, ReturnRequest request, AppPrincipal principal) {
        Rent rent = findRent(id);
        accessGuard.requireSameSpot(principal, rent.getSpotId());

        if (rent.getState() == RentStateDb.completed) {
            throw new ApiException(ErrorCode.RENT_ALREADY_CLOSED, "Аренда уже закрыта");
        }
        if (request.damaged()
                && (request.description() == null || request.description().isBlank())) {
            throw validationError("description", "Для повреждения требуется описание");
        }

        plpgsqlGateway.returnInventoryFromRent(id, request.damaged());
        entityManager.refresh(rent);

        BigDecimal paidPrice = recordRentCharge(rent, request.earlyReturn() == Boolean.TRUE);

        Inventory inventory = rent.getInventoryId() == null
                ? null
                : inventoryRepository.findById(rent.getInventoryId()).orElse(null);

        Long repairRequestId = null;
        if (request.damaged() && rent.getInventoryId() != null) {
            RepairRequest repairRequest = new RepairRequest();
            repairRequest.setInventoryId(rent.getInventoryId());
            repairRequest.setRepairCenterId(null);
            repairRequest.setPrice(0f);
            repairRequest.setStatus(RequestStatusDb.pending);
            repairRequest.setDescription(request.description());
            repairRequestId = repairRequestRepository.saveAndFlush(repairRequest).getId();
        }

        RentStateApi state = EnumBridge.toApi(rent.getState(), RentStateApi.class);
        InventoryStateApi inventoryState = inventory == null
                ? null
                : EnumBridge.toApi(inventory.getState(), InventoryStateApi.class);
        return new ReturnResponse(rent.getId(), state, inventoryState, repairRequestId, paidPrice);
    }

    /**
     * fixes #16: фиксирует фактическую сумму аренды и момент возврата.
     *
     * <p>Тариф — {@code Pricing(InventoryID, SpotID).Price} за час. Для досрочного
     * возврата сумма пропорциональна фактическому времени (по часам, округление
     * вверх), но не менее чем за 1 час и не больше полной стоимости.
     * Без тарифа в базе сумма {@code 0.00}.
     */
    private BigDecimal recordRentCharge(Rent rent, boolean earlyReturn) {
        LocalDateTime now = dbClock.now();
        rent.setCompletedAt(now);

        Float hourlyPrice = rent.getInventoryId() == null ? null : pricingRepository
                .findByIdInventoryIdAndIdSpotId(rent.getInventoryId(), rent.getSpotId())
                .map(Pricing::getPrice)
                .orElse(null);
        if (hourlyPrice == null) {
            rent.setPrice(0f);
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        long plannedHours = ceilHours(rent.getDuration());
        long billedHours = plannedHours;
        if (earlyReturn) {
            long factHours = ceilHours(Duration.between(rent.getStartAt(), now));
            billedHours = Math.max(1L, Math.min(factHours, plannedHours));
        }

        float paid = hourlyPrice * billedHours;
        rent.setPrice(paid);
        return BigDecimal.valueOf(paid).setScale(2, RoundingMode.HALF_UP);
    }

    /** Часы интервала, округлённые вверх, минимум 1 час. */
    private static long ceilHours(Duration interval) {
        long millis = Math.max(0L, interval.toMillis());
        return Math.max(1L, (long) Math.ceil(millis / 3_600_000.0));
    }

    private Rent findRent(long id) {
        return rentRepository.findById(id)
                .orElseThrow(() -> notFound("Аренда не найдена"));
    }

    private void checkReadAccess(Rent rent, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        if (principal.role() == UserRole.CLIENT) {
            if (!Objects.equals(rent.getClientId(), principal.id())) {
                throw new ApiException(ErrorCode.FORBIDDEN, "Аренда принадлежит другому клиенту");
            }
            return;
        }
        accessGuard.requireSameSpot(principal, rent.getSpotId());
    }

    private PageResponse<RentResponse> mapPage(Page<Rent> page) {
        List<Rent> content = page.getContent();
        RentContext context = loadContext(content);
        LocalDateTime now = dbClock.now();
        List<RentResponse> items = content.stream()
                .map(rent -> toResponse(rent, context, now))
                .toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private RentContext loadContext(List<Rent> rents) {
        Set<Long> clientIds = rents.stream()
                .map(Rent::getClientId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> clientNames = clientRepository.findAllByIdIn(clientIds).stream()
                .collect(Collectors.toMap(Client::getId, Client::getName));

        Set<Long> employeeIds = rents.stream()
                .map(Rent::getEmployeeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> employeeNames = employeeRepository.findAllByIdIn(employeeIds).stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getName));

        Set<Long> inventoryIds = rents.stream()
                .map(Rent::getInventoryId)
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

        Set<Long> spotIds = rents.stream()
                .map(Rent::getSpotId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> spotAddresses = rentalSpotRepository.findAllByIdIn(spotIds).stream()
                .collect(Collectors.toMap(RentalSpot::getId, RentalSpot::getAddress));

        return new RentContext(clientNames, employeeNames, inventories, typeNames, spotAddresses);
    }

    private RentResponse toResponse(Rent rent, RentContext context, LocalDateTime now) {
        Inventory inventory = rent.getInventoryId() == null
                ? null
                : context.inventories().get(rent.getInventoryId());
        String typeName = inventory == null || inventory.getTypeId() == null
                ? null
                : context.typeNames().get(inventory.getTypeId());
        Float size = inventory == null ? null : inventory.getSize();
        String clientName = context.clientNames().get(rent.getClientId());
        String employeeName = rent.getEmployeeId() == null
                ? null
                : context.employeeNames().get(rent.getEmployeeId());
        String spotAddress = rent.getSpotId() == null
                ? null
                : context.spotAddresses().get(rent.getSpotId());
        return rentMapper.toResponse(rent, clientName, employeeName, typeName, size,
                spotAddress, now);
    }

    private static ApiException notFound(String detail) {
        return new ApiException(ErrorCode.NOT_FOUND, detail);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    private record RentContext(Map<Long, String> clientNames,
                               Map<Long, String> employeeNames,
                               Map<Long, Inventory> inventories,
                               Map<Long, String> typeNames,
                               Map<Long, String> spotAddresses) {
    }
}