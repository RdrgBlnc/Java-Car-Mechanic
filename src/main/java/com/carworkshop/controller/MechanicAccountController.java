package com.carworkshop.controller;

import com.carworkshop.dto.request.LinkUserRequest;
import com.carworkshop.model.Mechanic;
import com.carworkshop.service.MechanicAccountService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** PUT /api/mechanics/{code}/user  {"username": "engine1"}  (ADMIN): the mechanic logs in as that user. */
@RestController
@RequestMapping("/api/mechanics/{code}/user")
public class MechanicAccountController {

    public record MechanicAccountResponse(String mechanicCode, String mechanicName, String specialty,
                                          String username) {

        static MechanicAccountResponse from(Mechanic mechanic) {
            return new MechanicAccountResponse(mechanic.getCode(), mechanic.getFullName(),
                    mechanic.getSpecialty().name(), mechanic.getUser().getUsername());
        }
    }

    private final MechanicAccountService mechanicAccountService;

    public MechanicAccountController(MechanicAccountService mechanicAccountService) {
        this.mechanicAccountService = mechanicAccountService;
    }

    @PutMapping
    public MechanicAccountResponse linkUser(@PathVariable String code, @Valid @RequestBody LinkUserRequest request) {
        return MechanicAccountResponse.from(mechanicAccountService.linkUser(code, request.username()));
    }
}
