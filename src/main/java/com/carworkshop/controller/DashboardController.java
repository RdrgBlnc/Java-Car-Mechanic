package com.carworkshop.controller;

import com.carworkshop.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** C6 (bonus): the administration dashboard as a Thymeleaf page. Read-only, so no user header is needed. */
@Controller
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        model.addAttribute("view", dashboardService.build());
        return "dashboard";
    }
}
