package com.example.be.service.system.service;

import com.example.be.dto.response.system.SystemHealthResponse;

/**
 * Interface tầng Service cho chức năng kiểm tra sức khỏe hệ thống (Health Check).
 */
public interface SystemHealthService {

    /**
     * Kiểm tra kết nối thực tế tới Database và Redis, sau đó trả về trạng thái tổng hợp.
     */
    SystemHealthResponse checkHealth();
}
