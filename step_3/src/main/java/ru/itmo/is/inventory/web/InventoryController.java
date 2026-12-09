package ru.itmo.is.inventory.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.common.web.PaginationSupport;
import ru.itmo.is.common.web.SortWhitelist;
import ru.itmo.is.inventory.service.InventoryHistoryService;
import ru.itmo.is.inventory.service.InventoryInsightsService;
import ru.itmo.is.inventory.service.InventoryService;
import ru.itmo.is.inventory.service.PurchaseService;
import ru.itmo.is.inventory.web.dto.AttentionItemResponse;
import ru.itmo.is.inventory.web.dto.DamageRequest;
import ru.itmo.is.inventory.web.dto.HistoryEntryResponse;
import ru.itmo.is.inventory.web.dto.InventoryItemResponse;
import ru.itmo.is.inventory.web.dto.InventorySearchCriteria;
import ru.itmo.is.inventory.web.dto.PricingRequest;
import ru.itmo.is.inventory.web.dto.PurchaseRequest;
import ru.itmo.is.inventory.web.dto.PurchaseResponse;
import ru.itmo.is.inventory.web.dto.RepairRecommendationResponse;
import ru.itmo.is.inventory.web.dto.WriteOffRequest;
import ru.itmo.is.repair.web.dto.RepairRequestResponse;

import java.util.Arrays;
import java.util.List;

/** FR-INV-1 ... FR-INV-9 (P0 read/write + P1 extras, PLAYBOOK §9/M4 and §14.5/M10). */
@RestController
@Validated
public class InventoryController {

    private final InventoryService inventoryService;
    private final PurchaseService purchaseService;
    private final InventoryHistoryService inventoryHistoryService;
    private final InventoryInsightsService inventoryInsightsService;

    public InventoryController(InventoryService inventoryService,
                               PurchaseService purchaseService,
                               InventoryHistoryService inventoryHistoryService,
                               InventoryInsightsService inventoryInsightsService) {
        this.inventoryService = inventoryService;
        this.purchaseService = purchaseService;
        this.inventoryHistoryService = inventoryHistoryService;
        this.inventoryInsightsService = inventoryInsightsService;
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<InventoryItemResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "typeId", required = false) Long typeId,
            @RequestParam(name = "itemSize", required = false) Float itemSize,
            @RequestParam(name = "state", required = false) InventoryStateApi state,
            @RequestParam(name = "condition", required = false) InventoryConditionApi condition,
            @RequestParam(name = "search", required = false) String search,
            HttpServletRequest request,
            @CurrentUser AppPrincipal principal) {
        InventorySearchCriteria criteria = new InventorySearchCriteria(
                spotId, typeId, itemSize, state, condition, search);
        Pageable pageable = PaginationSupport.pageable(page, size,
                rawSortParameters(request), SortWhitelist.INVENTORY);
        return inventoryService.list(criteria, pageable, principal);
    }

    /** Literal mapping must be declared before {@code /inventory/{id}} (D-P1-02). */
    @GetMapping("/inventory/attention")
    @PreAuthorize("hasRole('MANAGER')")
    public List<AttentionItemResponse> attention(
            @RequestParam(name = "spotId", required = false) Long spotId) {
        return inventoryInsightsService.attention(spotId);
    }

    @GetMapping("/inventory/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public InventoryItemResponse get(@PathVariable("id") long id,
                                     @CurrentUser AppPrincipal principal) {
        return inventoryService.get(id, principal);
    }

    @GetMapping("/inventory/{id}/history")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<HistoryEntryResponse> history(@PathVariable("id") long id,
                                              @CurrentUser AppPrincipal principal) {
        return inventoryHistoryService.history(id, principal);
    }

    @PutMapping("/inventory/{id}/pricing")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> setPricing(@PathVariable("id") long id,
                                           @Valid @RequestBody PricingRequest request) {
        inventoryService.setPricing(id, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/inventory/{id}/repair-recommendation")
    @PreAuthorize("hasRole('MANAGER')")
    public RepairRecommendationResponse repairRecommendation(@PathVariable("id") long id) {
        return inventoryInsightsService.repairRecommendation(id);
    }

    @PostMapping("/inventory/purchases")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<PurchaseResponse> purchase(@Valid @RequestBody PurchaseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseService.purchase(request));
    }

    @PostMapping("/inventory/{id}/write-off")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> writeOff(@PathVariable("id") long id,
                                         @Valid @RequestBody WriteOffRequest request) {
        inventoryService.writeOff(id, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/inventory/{id}/damage")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<RepairRequestResponse> damage(
            @PathVariable("id") long id,
            @Valid @RequestBody DamageRequest request,
            @CurrentUser AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventoryService.registerDamage(id, request, principal));
    }

    /**
     * Raw values are used instead of a bound {@code List<String>}: Spring's
     * StringToCollectionConverter splits "size,desc" into two elements, which would
     * be indistinguishable from ?sort=size&sort=desc. Commas are parsed by SortWhitelist.
     */
    private static List<String> rawSortParameters(HttpServletRequest request) {
        String[] values = request.getParameterValues("sort");
        if (values == null) {
            return null;
        }
        return Arrays.asList(values);
    }
}