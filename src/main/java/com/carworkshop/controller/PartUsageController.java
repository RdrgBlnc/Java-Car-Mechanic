package com.carworkshop.controller;

import com.carworkshop.dto.request.PartUsageRequest;
import com.carworkshop.dto.response.CostSummaryResponse;
import com.carworkshop.dto.response.PartUsageResponse;
import com.carworkshop.service.CostService;
import com.carworkshop.service.PartUsageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Spare parts on a repair order's jobs (F5) and the order's cost summary (F6). */
@RestController
@RequestMapping("/api/repair-orders/{code}")
public class PartUsageController {

    private final PartUsageService partUsageService;
    private final CostService costService;

    public PartUsageController(PartUsageService partUsageService, CostService costService) {
        this.partUsageService = partUsageService;
        this.costService = costService;
    }

    /** PLANNED (OPEN/QUOTED order), RESERVED (APPROVED) or CONSUMED (IN_PROGRESS), depending on the order. */
    @PostMapping("/jobs/{jobId}/parts")
    @ResponseStatus(HttpStatus.CREATED)
    public PartUsageResponse addPart(@PathVariable String code, @PathVariable Long jobId,
                                     @Valid @RequestBody PartUsageRequest request) {
        PartUsageService.PartLineResult result = partUsageService.addPart(code, jobId, request);
        return PartUsageResponse.from(result.usage(), result.costWarning());
    }

    /** A planned or reserved part is used during the work. */
    @PostMapping("/jobs/{jobId}/parts/{usageId}/consume")
    public PartUsageResponse consumePart(@PathVariable String code, @PathVariable Long jobId,
                                         @PathVariable Long usageId) {
        PartUsageService.PartLineResult result = partUsageService.consumePart(code, jobId, usageId);
        return PartUsageResponse.from(result.usage(), result.costWarning());
    }

    /** A planned or reserved part is not needed: it becomes RELEASED and reserved units go back to stock. */
    @DeleteMapping("/jobs/{jobId}/parts/{usageId}")
    public PartUsageResponse removePart(@PathVariable String code, @PathVariable Long jobId,
                                        @PathVariable Long usageId) {
        return PartUsageResponse.from(partUsageService.removePart(code, jobId, usageId));
    }

    @GetMapping("/parts")
    public List<PartUsageResponse> listParts(@PathVariable String code) {
        return partUsageService.listForOrder(code).stream().map(PartUsageResponse::from).toList();
    }

    /** Estimate vs quote vs actual vs invoiced vs paid. */
    @GetMapping("/costs")
    public CostSummaryResponse costs(@PathVariable String code) {
        return costService.summarize(code);
    }
}
