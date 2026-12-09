package ru.itmo.is.booking.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.booking.domain.Booking;
import ru.itmo.is.booking.mapper.BookingMapper;
import ru.itmo.is.booking.repository.BookingRepository;
import ru.itmo.is.booking.repository.BookingSpecifications;
import ru.itmo.is.booking.web.dto.BookingCreateRequest;
import ru.itmo.is.booking.web.dto.BookingResponse;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.common.api.BookingStatusApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.security.AccessGuard;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.repository.InventoryBatchLoader;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PlacementRow;
import ru.itmo.is.inventory.repository.PricingRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import ru.itmo.is.clientnotification.service.ClientNotificationService;

/** FR-BKG-1…FR-BKG-5 (PLAYBOOK §9/M5). */
@Service
public class BookingService {

    private static final Set<InventoryStateDb> UNAVAILABLE_STATES = Set.of(
            InventoryStateDb.needs_repair,
            InventoryStateDb.in_repair,
            InventoryStateDb.written_off);

    private static final long BUFFER_MINUTES = 20L;
    private static final DateTimeFormatter START_LABEL =
            DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    private final BookingRepository bookingRepository;
    private final ClientRepository clientRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final PricingRepository pricingRepository;
    private final InventoryBatchLoader inventoryBatchLoader;
    private final BookingMapper bookingMapper;
    private final BookingStateRecalculator bookingStateRecalculator;
    private final ClientNotificationService clientNotificationService;
    private final DbClock dbClock;
    private final AccessGuard accessGuard;

    public BookingService(BookingRepository bookingRepository,
                          ClientRepository clientRepository,
                          InventoryRepository inventoryRepository,
                          InventoryTypeRepository inventoryTypeRepository,
                          PricingRepository pricingRepository,
                          InventoryBatchLoader inventoryBatchLoader,
                          BookingMapper bookingMapper,
                          BookingStateRecalculator bookingStateRecalculator,
                          ClientNotificationService clientNotificationService,
                          DbClock dbClock,
                          AccessGuard accessGuard) {
        this.bookingRepository = bookingRepository;
        this.clientRepository = clientRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.pricingRepository = pricingRepository;
        this.inventoryBatchLoader = inventoryBatchLoader;
        this.bookingMapper = bookingMapper;
        this.bookingStateRecalculator = bookingStateRecalculator;
        this.clientNotificationService = clientNotificationService;
        this.dbClock = dbClock;
        this.accessGuard = accessGuard;
    }

    /** FR-BKG-1. */
    @Transactional
    public BookingResponse create(BookingCreateRequest request, AppPrincipal principal) {
        if (!request.start().isBefore(request.end())) {
            throw validationError("end", "Время окончания должно быть позже времени начала");
        }

        Inventory inventory = inventoryRepository.findById(request.inventoryId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Инвентарь не найден"));

        if (UNAVAILABLE_STATES.contains(inventory.getState())
                || inventory.getCondition() == InventoryConditionDb.damaged) {
            throw new ApiException(ErrorCode.INVENTORY_NOT_AVAILABLE,
                    "Инвентарь недоступен для бронирования");
        }

        if (bookingRepository.hasOverlap(
                inventory.getId(),
                request.start().minusMinutes(BUFFER_MINUTES),
                request.end().plusMinutes(BUFFER_MINUTES))) {
            throw new ApiException(ErrorCode.BOOKING_CONFLICT,
                    "Пересечение с существующей бронью");
        }

        PlacementRow placement = loadPlacement(inventory.getId());
        if (placement == null) {
            throw validationError("inventoryId", "Предмет не размещён на точке проката");
        }
        Float dailyRate = pricingRepository
                .findByIdInventoryIdAndIdSpotId(inventory.getId(), placement.spotId())
                .map(Pricing::getPrice)
                .orElse(null);
        if (dailyRate == null) {
            throw validationError("inventoryId", "Тариф для предмета на точке не задан");
        }

        long days = rentalDays(request.start(), request.end());
        BigDecimal price = BigDecimal.valueOf(dailyRate.doubleValue())
                .multiply(BigDecimal.valueOf(days))
                .setScale(2, RoundingMode.HALF_UP);

        Booking booking = new Booking();
        booking.setClientId(principal.id());
        booking.setInventoryId(inventory.getId());
        booking.setBookingStart(request.start());
        booking.setBookingEnd(request.end());
        booking.setBookingPrice(price.floatValue());

        Booking saved = bookingRepository.saveAndFlush(booking);

        String clientName = clientRepository.findById(principal.id())
                .map(Client::getName)
                .orElse(null);
        String typeName = inventoryTypeRepository.findById(inventory.getTypeId())
                .map(InventoryType::getName)
                .orElse(null);
        return bookingMapper.toResponse(saved, clientName, typeName, inventory.getSize(),
                placement, dbClock.now());
    }

    /** FR-BKG-2. */
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> my(BookingStatusApi status, Pageable pageable,
                                            AppPrincipal principal) {
        Specification<Booking> specification = Specification.allOf(
                BookingSpecifications.clientIs(principal.id()),
                BookingSpecifications.statusIs(status));
        return mapPage(bookingRepository.findAll(specification, pageable));
    }

    /** FR-BKG-5. */
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listForEmployee(Long spotId, LocalDate dateFrom,
                                                          LocalDate dateTo, Long clientId,
                                                          BookingStatusApi status,
                                                          Pageable pageable,
                                                          AppPrincipal principal) {
        Long effectiveSpotId = accessGuard.effectiveSpotFilter(principal, spotId);
        Specification<Booking> specification = Specification.allOf(
                BookingSpecifications.spotIs(effectiveSpotId),
                BookingSpecifications.clientIs(clientId),
                BookingSpecifications.overlapsDates(dateFrom, dateTo),
                BookingSpecifications.statusIs(status));
        return mapPage(bookingRepository.findAll(specification, pageable));
    }

    /** FR-BKG-3. */
    @Transactional(readOnly = true)
    public BookingResponse get(long id, AppPrincipal principal) {
        Booking booking = findBooking(id);
        checkReadAccess(booking, principal);
        LocalDateTime now = dbClock.now();
        BookingContext context = loadContext(List.of(booking));
        return toResponse(booking, context, now);
    }

    /** FR-BKG-4 + компенсация №1. */
    @Transactional
    public void cancel(long id, AppPrincipal principal) {
        cancel(id, null, principal);
    }

    /**
     * fixes round-3 #4: отмена бронирования сотрудником с необязательным
     * сообщением клиенту; клиент получает уведомление (сотруднику полезно
     * объяснить причину). Сообщение необязательно — тогда уведомление содержит
     * только факт отмены.
     */
    @Transactional
    public void cancel(long id, String message, AppPrincipal principal) {
        Booking booking = findBooking(id);
        checkReadAccess(booking, principal);

        if (bookingRepository.isStarted(id)) {
            throw new ApiException(ErrorCode.BOOKING_CONFLICT,
                    "Нельзя отменить уже начавшуюся бронь");
        }

        Long inventoryId = booking.getInventoryId();
        String typeName = inventoryId == null ? null : inventoryTypeRepository
                .findById(loadInventoryType(inventoryId)).map(InventoryType::getName).orElse(null);
        String startLabel = formatStart(booking);
        boolean staffCancel = principal.role() != UserRole.CLIENT;

        if (staffCancel) {
            String trimmed = message == null ? null : message.trim();
            if (trimmed != null && trimmed.length() > 500) {
                throw validationError("message", "Сообщение не должно превышать 500 символов");
            }
            clientNotificationService.createBookingCancelled(
                    booking.getClientId(), typeName, startLabel, trimmed);
        }

        bookingRepository.delete(booking);
        bookingRepository.flush();
        if (inventoryId != null) {
            bookingStateRecalculator.recalculate(inventoryId);
        }
    }

    private Long loadInventoryType(Long inventoryId) {
        return inventoryRepository.findById(inventoryId)
                .map(Inventory::getTypeId)
                .orElse(null);
    }

    private String formatStart(Booking booking) {
        return booking.getBookingStart() == null ? "" : START_LABEL.format(booking.getBookingStart());
    }

    private Booking findBooking(long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Бронь не найдена"));
    }

    private void checkReadAccess(Booking booking, AppPrincipal principal) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        if (principal.role() == UserRole.CLIENT) {
            if (!Objects.equals(booking.getClientId(), principal.id())) {
                throw forbidden();
            }
            return;
        }
        PlacementRow placement = loadPlacement(booking.getInventoryId());
        accessGuard.requireSameSpot(principal, placement == null ? null : placement.spotId());
    }

    private PlacementRow loadPlacement(Long inventoryId) {
        if (inventoryId == null) {
            return null;
        }
        return inventoryBatchLoader.loadPlacements(List.of(inventoryId)).get(inventoryId);
    }

    private PageResponse<BookingResponse> mapPage(Page<Booking> page) {
        List<Booking> content = page.getContent();
        BookingContext context = loadContext(content);
        LocalDateTime now = dbClock.now();
        List<BookingResponse> items = content.stream()
                .map(booking -> toResponse(booking, context, now))
                .toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private BookingContext loadContext(List<Booking> bookings) {
        Set<Long> clientIds = bookings.stream()
                .map(Booking::getClientId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> clientNames = clientRepository.findAllByIdIn(clientIds).stream()
                .collect(Collectors.toMap(Client::getId, Client::getName));

        Set<Long> inventoryIds = bookings.stream()
                .map(Booking::getInventoryId)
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

        Map<Long, PlacementRow> placements = inventoryBatchLoader.loadPlacements(inventoryIds);
        return new BookingContext(clientNames, inventories, typeNames, placements);
    }

    private BookingResponse toResponse(Booking booking, BookingContext context, LocalDateTime now) {
        Inventory inventory = booking.getInventoryId() == null
                ? null
                : context.inventories().get(booking.getInventoryId());
        String typeName = inventory == null || inventory.getTypeId() == null
                ? null
                : context.typeNames().get(inventory.getTypeId());
        Float size = inventory == null ? null : inventory.getSize();
        PlacementRow placement = booking.getInventoryId() == null
                ? null
                : context.placements().get(booking.getInventoryId());
        return bookingMapper.toResponse(
                booking,
                context.clientNames().get(booking.getClientId()),
                typeName,
                size,
                placement,
                now);
    }

    private static long rentalDays(LocalDateTime start, LocalDateTime end) {
        long seconds = Duration.between(start, end).getSeconds();
        long days = (long) Math.ceil(seconds / 86_400.0);
        return Math.max(1L, days);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }

    private static ApiException forbidden() {
        return new ApiException(ErrorCode.FORBIDDEN, "Объект принадлежит другому клиенту");
    }

    private record BookingContext(Map<Long, String> clientNames,
                                  Map<Long, Inventory> inventories,
                                  Map<Long, String> typeNames,
                                  Map<Long, PlacementRow> placements) {
    }
}