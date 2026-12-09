package com.example.be.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ánh xạ cấu hình Cookie từ application.properties.
 * Prefix: cookie.*
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "cookie")
public class CookieProperties {

    /** Tên Cookie chứa Access Token. Mặc định: "accessToken". */
    private String accessTokenName;

    /** Tên Cookie chứa Refresh Token. Mặc định: "refreshToken". */
    private String refreshTokenName;

    /**
     * Cờ bật/tắt thuộc tính Secure trên HTTP-Only Cookie, ánh xạ từ dòng cookie.secure trong application.properties.
     * Đặt mặc định là false để khi chạy ở máy local (HTTP thường, không có SSL) trình duyệt vẫn lưu và gửi cookie bình thường.
     * Khi lên server EC2 có HTTPS, biến COOKIE_SECURE=true trong .env sẽ ghi đè thành true để trình duyệt chỉ truyền cookie qua kênh mã hóa.
     */
    private boolean secure = false;
}
