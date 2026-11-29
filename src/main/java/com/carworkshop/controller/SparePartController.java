package com.carworkshop.controller;

import com.carworkshop.dto.request.QuantityRequest;
import com.carworkshop.dto.request.SparePartRequest;
import com.carworkshop.dto.request.SparePartUpdateRequest;
import com.carworkshop.dto.response.SparePartResponse;
import com.carworkshop.service.SparePartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** F5 spare-parts catalogue and stock. The service checks the role (PARTS_MANAGER / ADMIN for changes). */
@RestController
@RequestMapping("/api/parts")
public class SparePartController {

    private final SparePartService sparePartService;

    public SparePartController(SparePartService sparePartService) {
        this.sparePartService = sparePartService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SparePartResponse create(@Valid @RequestBody SparePartRequest request) {
        return SparePartResponse.from(sparePartService.createPart(request));
    }

    /** GET /api/parts?search=brake  |  GET /api/parts?lowStock=true */
    @GetMapping
    public List<SparePartResponse> list(@RequestParam(required = false) String search,
                                        @RequestParam(defaultValue = "false") boolean lowStock) {
        return sparePartService.listParts(search, lowStock).stream().map(SparePartResponse::from).toList();
    }

    @GetMapping("/{code}")
    public SparePartResponse get(@PathVariable String code) {
        return SparePartResponse.from(sparePartService.getPart(code));
    }

    @PutMapping("/{code}")
    public SparePartResponse update(@PathVariable String code, @Valid @RequestBody SparePartUpdateRequest request) {
        return SparePartResponse.from(sparePartService.updatePart(code, request));
    }

    /** Goods received: {"quantity": 10} */
    @PostMapping("/{code}/stock")
    public SparePartResponse addStock(@PathVariable String code, @Valid @RequestBody QuantityRequest request) {
        return SparePartResponse.from(sparePartService.addStock(code, request.quantity()));
    }

    @PostMapping("/{code}/deactivate")
    public SparePartResponse deactivate(@PathVariable String code) {
        return SparePartResponse.from(sparePartService.deactivate(code));
    }
}
