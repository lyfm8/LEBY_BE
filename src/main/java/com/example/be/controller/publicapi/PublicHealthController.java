package com.example.be.controller.publicapi;

import com.example.be.common.ApiResponse;
import com.example.be.dto.response.system.SystemHealthResponse;
import com.example.be.service.system.implement.SystemHealthServiceImpl;
import com.example.be.service.system.service.SystemHealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller công khai cung cấp API kiểm tra sức khỏe (GET /api/public/health).
 * Nhờ nằm dưới /api/public/** nên SecurityConfig đã cho phép truy cập không cần đăng nhập
 * để bước Health Check sau khi deploy trên GitHub Actions gọi kiểm tra trực tiếp.
 */
@RestController
@RequestMapping("/api/public/health")
@RequiredArgsConstructor
public class PublicHealthController {

    private final SystemHealthService systemHealthService;

    /**
     * Trả về HTTP 200 OK nếu Database và Redis đều khỏe (UP),
     * hoặc HTTP 503 Service Unavailable nếu có thành phần đang lỗi (DOWN).
     */
    @GetMapping
    public ResponseEntity<ApiResponse<SystemHealthResponse>> getHealth() {
        SystemHealthResponse health = systemHealthService.checkHealth();
        boolean isHealthy = SystemHealthServiceImpl.STATUS_UP.equals(health.getStatus());

        HttpStatus httpStatus = isHealthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        String message = isHealthy
                ? "Hệ thống đang hoạt động bình thường"
                : "Hệ thống đang gặp sự cố kết nối hạ tầng";

        return ResponseEntity.status(httpStatus)
                .body(ApiResponse.<SystemHealthResponse>builder()
                        .success(isHealthy)
                        .message(message)
                        .data(health)
                        .build());
    }
}
