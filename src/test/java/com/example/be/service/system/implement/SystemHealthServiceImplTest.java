package com.example.be.service.system.implement;

import com.example.be.dto.response.system.SystemHealthResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test cho SystemHealthServiceImpl (dùng Mockito, không cần kết nối DB/Redis thật).
 */
@ExtendWith(MockitoExtension.class)
class SystemHealthServiceImplTest {

    @Mock
    private DataSource dataSource;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @InjectMocks
    private SystemHealthServiceImpl systemHealthService;

    @Test
    void checkHealth_whenDatabaseAndRedisAreUp_returnsUpStatus() throws SQLException {
        // Giả lập cả DB và Redis đều đang hoạt động bình thường.
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(true);
        when(stringRedisTemplate.execute(any(RedisCallback.class))).thenReturn("PONG");

        SystemHealthResponse response = systemHealthService.checkHealth();

        assertThat(response.getStatus()).isEqualTo(SystemHealthServiceImpl.STATUS_UP);
        assertThat(response.getDatabase()).isEqualTo(SystemHealthServiceImpl.STATUS_UP);
        assertThat(response.getRedis()).isEqualTo(SystemHealthServiceImpl.STATUS_UP);
        assertThat(response.getUptimeSeconds()).isGreaterThanOrEqualTo(0L);
        assertThat(response.getTimestamp()).isNotNull();
    }

    @Test
    void checkHealth_whenDatabaseFails_returnsDownStatus() throws SQLException {
        // Giả lập mất kết nối tới TiDB Cloud trong khi Redis vẫn sống.
        when(dataSource.getConnection()).thenThrow(new SQLException("Connection refused"));
        when(stringRedisTemplate.execute(any(RedisCallback.class))).thenReturn("PONG");

        SystemHealthResponse response = systemHealthService.checkHealth();

        assertThat(response.getStatus()).isEqualTo(SystemHealthServiceImpl.STATUS_DOWN);
        assertThat(response.getDatabase()).isEqualTo(SystemHealthServiceImpl.STATUS_DOWN);
        assertThat(response.getRedis()).isEqualTo(SystemHealthServiceImpl.STATUS_UP);
    }

    @Test
    void checkHealth_whenRedisFails_returnsDownStatus() throws SQLException {
        // Giả lập DB sống nhưng Upstash Redis bị lỗi kết nối.
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(true);
        when(stringRedisTemplate.execute(any(RedisCallback.class)))
                .thenThrow(new RuntimeException("Redis timeout"));

        SystemHealthResponse response = systemHealthService.checkHealth();

        assertThat(response.getStatus()).isEqualTo(SystemHealthServiceImpl.STATUS_DOWN);
        assertThat(response.getDatabase()).isEqualTo(SystemHealthServiceImpl.STATUS_UP);
        assertThat(response.getRedis()).isEqualTo(SystemHealthServiceImpl.STATUS_DOWN);
    }
}
