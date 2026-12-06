package ru.itmo.is.catalog.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.catalog.service.CatalogService;
import ru.itmo.is.catalog.web.dto.InventoryTypeRequest;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.RepairCenterResponse;
import ru.itmo.is.catalog.web.dto.RepairCenterRequest;
import ru.itmo.is.catalog.web.dto.SpotRequest;
import ru.itmo.is.catalog.web.dto.SpotResponse;

import java.util.List;

/** FR-CAT-1 ... FR-CAT-10 (P0 read + P1 CRUD, PLAYBOOK §14.4). */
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

    @PostMapping("/spots")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<SpotResponse> createSpot(@Valid @RequestBody SpotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSpot(request));
    }

    @PatchMapping("/spots/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public SpotResponse updateSpot(@PathVariable("id") long id,
                                   @Valid @RequestBody SpotRequest request) {
        return catalogService.updateSpot(id, request);
    }

    @DeleteMapping("/spots/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> deleteSpot(@PathVariable("id") long id) {
        catalogService.deleteSpot(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/inventory-types")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<InventoryTypeResponse> createInventoryType(
            @Valid @RequestBody InventoryTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createInventoryType(request));
    }

    @PatchMapping("/inventory-types/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public InventoryTypeResponse updateInventoryType(
            @PathVariable("id") long id,
            @Valid @RequestBody InventoryTypeRequest request) {
        return catalogService.updateInventoryType(id, request);
    }

    @DeleteMapping("/inventory-types/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> deleteInventoryType(@PathVariable("id") long id) {
        catalogService.deleteInventoryType(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/repair-centers")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<RepairCenterResponse> createRepairCenter(
            @Valid @RequestBody RepairCenterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createRepairCenter(request));
    }

    @PatchMapping("/repair-centers/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public RepairCenterResponse updateRepairCenter(
            @PathVariable("id") long id,
            @Valid @RequestBody RepairCenterRequest request) {
        return catalogService.updateRepairCenter(id, request);
    }

    @DeleteMapping("/repair-centers/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> deleteRepairCenter(@PathVariable("id") long id) {
        catalogService.deleteRepairCenter(id);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/repair-centers")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<RepairCenterResponse> repairCenters() {
        return catalogService.listRepairCenters();
    }
}