package com.example.be.service.system.implement;

import com.example.be.dto.response.system.SystemHealthResponse;
import com.example.be.service.system.service.SystemHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.time.Instant;

/**
 * Kiểm tra sức khỏe thực tế của hệ thống Backend sau khi triển khai.
 * Tự thử kết nối thật tới TiDB Cloud (MySQL) và Upstash Redis để chắc chắn ứng dụng chạy ổn.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemHealthServiceImpl implements SystemHealthService {

    public static final String STATUS_UP = "UP";
    public static final String STATUS_DOWN = "DOWN";
    private static final String REDIS_PONG = "PONG";
    // Giới hạn thời gian kiểm tra DB tối đa 3 giây để endpoint healthcheck không bị treo.
    private static final int DB_VALIDATION_TIMEOUT_SECONDS = 3;
    private static final long MILLIS_PER_SECOND = 1000L;

    private final DataSource dataSource;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public SystemHealthResponse checkHealth() {
        boolean isDatabaseUp = isDatabaseHealthy();
        boolean isRedisUp = isRedisHealthy();

        // Chỉ báo UP khi cả Database lẫn Redis đều đang kết nối bình thường.
        String overallStatus = (isDatabaseUp && isRedisUp) ? STATUS_UP : STATUS_DOWN;
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / MILLIS_PER_SECOND;

        return SystemHealthResponse.builder()
                .status(overallStatus)
                .database(isDatabaseUp ? STATUS_UP : STATUS_DOWN)
                .redis(isRedisUp ? STATUS_UP : STATUS_DOWN)
                .uptimeSeconds(uptimeSeconds)
                .timestamp(Instant.now())
                .build();
    }

    /**
     * Mở thử 1 kết nối từ HikariPool để kiểm tra TiDB Cloud có phản hồi không.
     */
    private boolean isDatabaseHealthy() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(DB_VALIDATION_TIMEOUT_SECONDS);
        } catch (Exception ex) {
            log.warn("Health check Database thất bại: {}", ex.getMessage());
            return false;
        }
    }

    /**
     * Gửi lệnh PING sang Upstash Redis; nhận lại "PONG" nghĩa là Redis đang thông suốt.
     */
    private boolean isRedisHealthy() {
        try {
            String reply = stringRedisTemplate.execute((RedisConnection connection) -> connection.ping());
            return REDIS_PONG.equalsIgnoreCase(reply);
        } catch (Exception ex) {
            log.warn("Health check Redis thất bại: {}", ex.getMessage());
            return false;
        }
    }
}
