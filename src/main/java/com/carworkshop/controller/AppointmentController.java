package com.carworkshop.controller;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.RescheduleRequest;
import com.carworkshop.dto.response.AppointmentResponse;
import com.carworkshop.model.Appointment;
import com.carworkshop.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@Valid @RequestBody AppointmentRequest request,
                                    @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.bookAppointment(request, user));
    }

    /**
     * GET /api/appointments?customer=CUS-0001          -> all appointments of a customer
     * GET /api/appointments?date=2026-12-02&mechanic=MEC-001 -> one day (today if no date)
     */
    @GetMapping
    public List<AppointmentResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String mechanic,
            @RequestParam(required = false) String customer) {
        List<Appointment> appointments = (customer != null && !customer.isBlank())
                ? appointmentService.getAppointmentsForCustomer(customer)
                : appointmentService.getAppointmentsForDay(date, mechanic);
        return appointments.stream().map(AppointmentResponse::from).toList();
    }

    @GetMapping("/{code}")
    public AppointmentResponse get(@PathVariable String code) {
        return AppointmentResponse.from(appointmentService.getAppointment(code));
    }

    @PutMapping("/{code}/reschedule")
    public AppointmentResponse reschedule(@PathVariable String code, @Valid @RequestBody RescheduleRequest request,
                                          @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.reschedule(code, request, user));
    }

    @PostMapping("/{code}/confirm")
    public AppointmentResponse confirm(@PathVariable String code,
                                       @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.confirm(code, user));
    }

    @PostMapping("/{code}/cancel")
    public AppointmentResponse cancel(@PathVariable String code,
                                      @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.cancel(code, user));
    }

    @PostMapping("/{code}/complete")
    public AppointmentResponse complete(@PathVariable String code,
                                        @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.complete(code, user));
    }

    @PostMapping("/{code}/missed")
    public AppointmentResponse markMissed(@PathVariable String code,
                                          @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return AppointmentResponse.from(appointmentService.markMissed(code, user));
    }
}
