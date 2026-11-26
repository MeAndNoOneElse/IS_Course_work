package ru.itmo.is.availability.web;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.availability.service.AvailabilityService;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;

import java.util.List;

/** FR-AVL-2: остатки по сети/точке (публичный). */
@RestController
@Validated
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/stock-summary")
    public List<StockSummaryItemResponse> stockSummary(
            @RequestParam(name = "spotId", required = false) Long spotId) {
        return availabilityService.stockSummary(spotId);
    }
}