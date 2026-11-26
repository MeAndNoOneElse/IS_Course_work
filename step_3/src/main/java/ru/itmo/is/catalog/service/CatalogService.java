package ru.itmo.is.catalog.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.mapper.CatalogMapper;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.SpotResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;

import java.util.List;

/** FR-CAT-1, FR-CAT-2, FR-CAT-6 (P0 read). */
@Service
public class CatalogService {

    private final RentalSpotRepository rentalSpotRepository;
    private final InventoryTypeRepository inventoryTypeRepository;
    private final CatalogMapper catalogMapper;

    public CatalogService(RentalSpotRepository rentalSpotRepository,
                          InventoryTypeRepository inventoryTypeRepository,
                          CatalogMapper catalogMapper) {
        this.rentalSpotRepository = rentalSpotRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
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
        return rentalSpotRepository.findById(id)
                .map(catalogMapper::toSpot)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Точка проката не найдена"));
    }

    @Transactional(readOnly = true)
    public List<InventoryTypeResponse> listInventoryTypes() {
        return inventoryTypeRepository.findAllByOrderByNameAsc().stream()
                .map(catalogMapper::toInventoryType)
                .toList();
    }
}