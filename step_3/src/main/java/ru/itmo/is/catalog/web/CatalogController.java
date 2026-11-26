package ru.itmo.is.catalog.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.catalog.service.CatalogService;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.SpotResponse;

import java.util.List;

/** FR-CAT-1/2/6: публичное чтение справочников (P0). */
@RestController
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/spots")
    public List<SpotResponse> spots() {
        return catalogService.listSpots();
    }

    @GetMapping("/spots/{id}")
    public SpotResponse spot(@PathVariable("id") long id) {
        return catalogService.getSpot(id);
    }

    @GetMapping("/inventory-types")
    public List<InventoryTypeResponse> inventoryTypes() {
        return catalogService.listInventoryTypes();
    }
}