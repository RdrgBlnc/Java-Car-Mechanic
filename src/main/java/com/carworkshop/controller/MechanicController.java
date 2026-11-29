package com.carworkshop.controller;

import com.carworkshop.dto.request.HourlyRateRequest;
import com.carworkshop.dto.request.MechanicRequest;
import com.carworkshop.dto.response.MechanicResponse;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.service.MechanicService;
import com.carworkshop.security.UserContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mechanics")
public class MechanicController {

    private final MechanicService mechanicService;
    private final UserContext userContext;

    public MechanicController(MechanicService mechanicService, UserContext userContext) {
        this.userContext = userContext;
        this.mechanicService = mechanicService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MechanicResponse register(@Valid @RequestBody MechanicRequest request) {
        return MechanicResponse.from(mechanicService.registerMechanic(request, userContext.currentUsername()));
    }

    /** GET /api/mechanics?specialty=ENGINE  (no specialty = all active mechanics) */
    @GetMapping
    public List<MechanicResponse> list(@RequestParam(required = false) Specialty specialty) {
        return mechanicService.listActiveMechanics(specialty).stream().map(MechanicResponse::from).toList();
    }

    @GetMapping("/{code}")
    public MechanicResponse get(@PathVariable String code) {
        return MechanicResponse.from(mechanicService.getMechanic(code));
    }

    @PatchMapping("/{code}/hourly-rate")
    public MechanicResponse changeHourlyRate(@PathVariable String code, @Valid @RequestBody HourlyRateRequest request) {
        return MechanicResponse.from(mechanicService.changeHourlyRate(code, request.hourlyRate(), userContext.currentUsername()));
    }

    @PostMapping("/{code}/deactivate")
    public MechanicResponse deactivate(@PathVariable String code) {
        return MechanicResponse.from(mechanicService.deactivateMechanic(code, userContext.currentUsername()));
    }
}
