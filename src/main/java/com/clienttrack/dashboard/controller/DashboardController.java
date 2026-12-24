package com.clienttrack.dashboard.controller;

import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.dashboard.dto.Activity;
import com.clienttrack.dashboard.dto.Analytics;
import com.clienttrack.dashboard.dto.Outstanding;
import com.clienttrack.dashboard.dto.RecentClient;
import com.clienttrack.dashboard.dto.Summary;
import com.clienttrack.dashboard.service.DashboardService;
import com.clienttrack.payment.dto.PaymentResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    ApiResponse<Summary> summary() {
        return ApiResponse.of(service.summary());
    }

    @GetMapping("/payment-analytics")
    ApiResponse<Analytics> analytics() {
        return ApiResponse.of(service.analytics());
    }

    @GetMapping("/outstanding")
    ApiResponse<List<Outstanding>> outstanding() {
        return ApiResponse.of(service.outstanding());
    }

    @GetMapping("/recent-clients")
    ApiResponse<List<RecentClient>> recentClients() {
        return ApiResponse.of(service.recentClients());
    }

    @GetMapping("/recent-payments")
    ApiResponse<List<PaymentResponse>> recentPayments() {
        return ApiResponse.of(service.recentPayments());
    }

    @GetMapping("/activity")
    ApiResponse<List<Activity>> activity() {
        return ApiResponse.of(service.activity());
    }
}
