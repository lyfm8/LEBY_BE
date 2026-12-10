package com.example.be.dto.response.system;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * DTO trả về trạng thái sức khỏe của Backend cho API GET /api/public/health.
 * Dùng để Docker và bước Health Check sau khi deploy trên GitHub Actions kiểm tra hệ thống còn sống hay không.
 */
@Getter
@Builder
public class SystemHealthResponse {

    /** Trạng thái chung của Backend: "UP" (hoạt động tốt) hoặc "DOWN" (mất kết nối DB hoặc Redis). */
    private final String status;

    /** Trạng thái kết nối thực tế tới TiDB Cloud / MySQL ("UP" hoặc "DOWN"). */
    private final String database;

    /** Trạng thái kết nối thực tế tới Upstash Redis ("UP" hoặc "DOWN"). */
    private final String redis;

    /** Số giây ứng dụng đã chạy liên tục kể từ lúc khởi động. */
    private final long uptimeSeconds;

    /** Thời điểm UTC thực hiện kiểm tra sức khỏe. */
    private final Instant timestamp;
}
