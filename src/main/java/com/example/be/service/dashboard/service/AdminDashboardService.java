package com.example.be.service.dashboard.service;

import com.example.be.dto.response.dashboard.AdminDashboardSummaryResponse;

import java.time.LocalDate;

/**
 * Service định nghĩa các nghiệp vụ thống kê phân tích số liệu cho Admin Dashboard.
 */
public interface AdminDashboardService {

    /**
     * Lấy toàn bộ số liệu thống kê tổng hợp của hệ thống theo bộ lọc thời gian.
     *
     * @param timeRange Khoảng thời gian lọc: "all", "today", "this_month", "30d", "7d", "custom"
     * @return AdminDashboardSummaryResponse DTO chứa KPI cards, biểu đồ tăng trưởng, phân bố AIM, top mô-đun khó và nhật ký hoạt động
     */
    default AdminDashboardSummaryResponse getDashboardSummary(String timeRange) {
        return getDashboardSummary(timeRange, null, null);
    }

    /**
     * Lấy toàn bộ số liệu thống kê tổng hợp của hệ thống theo bộ lọc thời gian và khoảng ngày tùy chọn.
     *
     * @param timeRange Khoảng thời gian lọc: "all", "today", "this_month", "30d", "7d", "custom"
     * @param startDate Ngày bắt đầu khi chọn bộ lọc tùy chỉnh ("custom")
     * @param endDate   Ngày kết thúc khi chọn bộ lọc tùy chỉnh ("custom")
     * @return AdminDashboardSummaryResponse DTO chứa số liệu thống kê tổng hợp
     */
    AdminDashboardSummaryResponse getDashboardSummary(String timeRange, LocalDate startDate, LocalDate endDate);
}
