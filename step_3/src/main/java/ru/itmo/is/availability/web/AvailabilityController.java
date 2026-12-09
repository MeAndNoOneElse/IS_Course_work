package ru.itmo.is.availability.web;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.availability.service.AvailabilityService;
import ru.itmo.is.availability.web.dto.AvailabilityItemResponse;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;

import java.time.LocalDateTime;
import java.util.List;

/** FR-AVL-1/2/3: публичные запросы доступности и остатков. */
@RestController
@Validated
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/spots/{spotId}/availability")
    public List<AvailabilityItemResponse> availability(
            @PathVariable("spotId") long spotId,
            @RequestParam("typeId") long typeId,
            @RequestParam("size") float size,
            @RequestParam("start") LocalDateTime start,
            @RequestParam("end") LocalDateTime end) {
        return availabilityService.findAvailable(spotId, typeId, size, start, end);
    }

    @GetMapping("/stock-summary")
    public List<StockSummaryItemResponse> stockSummary(
            @RequestParam(name = "spotId", required = false) Long spotId) {
        return availabilityService.stockSummary(spotId);
    }

    @GetMapping("/spots/{spotId}/sizes")
    public List<Float> sizes(@PathVariable("spotId") long spotId,
                             @RequestParam("typeId") long typeId) {
        return availabilityService.spotSizes(spotId, typeId);
    }
}