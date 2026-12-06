package ru.itmo.is.catalog.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.domain.RepairCenter;
import ru.itmo.is.catalog.mapper.CatalogMapper;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.catalog.repository.RepairCenterRepository;
import ru.itmo.is.catalog.web.dto.InventoryTypeRequest;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.RepairCenterRequest;
import ru.itmo.is.catalog.web.dto.RepairCenterResponse;
import ru.itmo.is.catalog.web.dto.SpotRequest;
import ru.itmo.is.catalog.web.dto.SpotResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.inventory.repository.InStockRepository;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.inventory.repository.PricingRepository;
import ru.itmo.is.inventory.repository.PurchaseRepository;
import ru.itmo.is.rent.repository.RentRepository;
import ru.itmo.is.repair.repository.RepairRequestRepository;
import ru.itmo.is.transfer.repository.TransferRepository;

import java.time.Duration;
import java.util.List;

/** FR-CAT-1 ... FR-CAT-10 (P0 read + P1 CRUD, PLAYBOOK §14.4). */
@Service
public class CatalogService {

    private final RentalSpotRepository rentalSpotRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final RepairCenterRepository repairCenterRepository;
    private final InStockRepository inStockRepository;
    private final RentRepository rentRepository;
    private final TransferRepository transferRepository;
    private final PricingRepository pricingRepository;
    private final InventoryRepository inventoryRepository;
    private final PurchaseRepository purchaseRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final CatalogMapper catalogMapper;

    public CatalogService(RentalSpotRepository rentalSpotRepository,
                          InventoryTypeRepository inventoryTypeRepository,
                          RepairCenterRepository repairCenterRepository,
                          InStockRepository inStockRepository,
                          RentRepository rentRepository,
                          TransferRepository transferRepository,
                          PricingRepository pricingRepository,
                          InventoryRepository inventoryRepository,
                          PurchaseRepository purchaseRepository,
                          RepairRequestRepository repairRequestRepository,
                          CatalogMapper catalogMapper) {
        this.rentalSpotRepository = rentalSpotRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.repairCenterRepository = repairCenterRepository;
        this.inStockRepository = inStockRepository;
        this.rentRepository = rentRepository;
        this.transferRepository = transferRepository;
        this.pricingRepository = pricingRepository;
        this.inventoryRepository = inventoryRepository;
        this.purchaseRepository = purchaseRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.catalogMapper = catalogMapper;
    }

    @Transactional(readOnly = true)
    public List<SpotResponse> listSpots() {
        return rentalSpotRepository.findAllByOrderByIdAsc().stream()
                .map(catalogMapper::toSpot)
                .toList();
    }

    @Transactional(readOnly = true)
    public SpotResponse getSpot(long id) {
        return catalogMapper.toSpot(findSpot(id));
    }

    @Transactional(readOnly = true)
    public List<InventoryTypeResponse> listInventoryTypes() {
        return inventoryTypeRepository.findAllByOrderByNameAsc().stream()
                .map(catalogMapper::toInventoryType)
                .toList();
    }

    @Transactional
    public SpotResponse createSpot(SpotRequest request) {
        String address = requireText(request.address(), "address", "Адрес обязателен");
        RentalSpot spot = new RentalSpot();
        spot.setAddress(address);
        return catalogMapper.toSpot(rentalSpotRepository.saveAndFlush(spot));
    }

    @Transactional
    public SpotResponse updateSpot(long id, SpotRequest request) {
        RentalSpot spot = findSpot(id);
        spot.setAddress(requireText(request.address(), "address", "Адрес обязателен"));
        return catalogMapper.toSpot(rentalSpotRepository.saveAndFlush(spot));
    }

    @Transactional
    public void deleteSpot(long id) {
        RentalSpot spot = findSpot(id);
        boolean inUse = inStockRepository.existsByIdSpotId(id)
                || rentRepository.existsBySpotId(id)
                || transferRepository.existsBySenderSpotIdOrRecipientSpotId(id, id)
                || pricingRepository.existsByIdSpotId(id);
        if (inUse) {
            throw entityInUse("Точка проката с id " + id + " используется");
        }
        rentalSpotRepository.delete(spot);
    }

    @Transactional
    public InventoryTypeResponse createInventoryType(InventoryTypeRequest request) {
        InventoryType type = new InventoryType();
        type.setName(requireText(request.name(), "name", "Название обязательно"));
        type.setDurability(toDurability(request.durabilityDays()));
        return catalogMapper.toInventoryType(inventoryTypeRepository.saveAndFlush(type));
    }

    @Transactional
    public InventoryTypeResponse updateInventoryType(long id, InventoryTypeRequest request) {
        InventoryType type = findInventoryType(id);
        type.setName(requireText(request.name(), "name", "Название обязательно"));
        type.setDurability(toDurability(request.durabilityDays()));
        return catalogMapper.toInventoryType(inventoryTypeRepository.saveAndFlush(type));
    }

    @Transactional
    public void deleteInventoryType(long id) {
        InventoryType type = findInventoryType(id);
        if (inventoryRepository.existsByTypeId(id) || purchaseRepository.existsByTypeId(id)) {
            throw entityInUse("Тип инвентаря с id " + id + " используется");
        }
        inventoryTypeRepository.delete(type);
    }

    @Transactional(readOnly = true)
    public List<RepairCenterResponse> listRepairCenters() {
        return repairCenterRepository.findAllByOrderByIdAsc().stream()
                .map(catalogMapper::toRepairCenter)
                .toList();
    }

    @Transactional
    public RepairCenterResponse createRepairCenter(RepairCenterRequest request) {
        RepairCenter center = new RepairCenter();
        center.setAddress(requireText(request.address(), "address", "Адрес обязателен"));
        return catalogMapper.toRepairCenter(repairCenterRepository.saveAndFlush(center));
    }

    @Transactional
    public RepairCenterResponse updateRepairCenter(long id, RepairCenterRequest request) {
        RepairCenter center = findRepairCenter(id);
        center.setAddress(requireText(request.address(), "address", "Адрес обязателен"));
        return catalogMapper.toRepairCenter(repairCenterRepository.saveAndFlush(center));
    }

    @Transactional
    public void deleteRepairCenter(long id) {
        RepairCenter center = findRepairCenter(id);
        if (repairRequestRepository.existsByRepairCenterId(id)) {
            throw entityInUse("Ремонтный пункт с id " + id + " используется");
        }
        repairCenterRepository.delete(center);
    }
    private RepairCenter findRepairCenter(long id) {
        return repairCenterRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "Ремонтный пункт не найден"));
    }
    private RentalSpot findSpot(long id) {
        return rentalSpotRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "Точка проката не найдена"));
    }

    private InventoryType findInventoryType(long id) {
        return inventoryTypeRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "Тип инвентаря не найден"));
    }

    private static String requireText(String value, String field, String message) {
        if (value == null) {
            throw validationError(field, message);
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw validationError(field, message);
        }
        return trimmed;
    }

    private static Duration toDurability(Integer durabilityDays) {
        return durabilityDays == null ? null : Duration.ofDays(durabilityDays);
    }

    private static ApiException entityInUse(String detail) {
        return new ApiException(ErrorCode.ENTITY_IN_USE, detail);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}