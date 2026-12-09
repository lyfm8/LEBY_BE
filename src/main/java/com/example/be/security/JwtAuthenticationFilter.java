package com.example.be.security;

import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.entity.user.User;
import com.example.be.repository.user.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Filter xác thực JWT chạy một lần cho mỗi request.
 *
 * Luồng:
 * 1. Đọc accessToken từ Cookie.
 * 2. Nếu không có Cookie → bỏ qua (request public sẽ vẫn hoạt động).
 * 3. Có Cookie → parseAccessToken() → lấy userId và version.
 * 4. Truy vấn DB lấy User theo userId.
 * 5. So sánh tokenVersion: nếu không khớp → throw TOKEN_VERSION_MISMATCH.
 * 6. Tạo Authentication và set vào SecurityContextHolder.
 *
 * Lưu ý: Nếu token hết hạn hoặc bị giả mạo, JwtTokenProvider sẽ throw BaseException.
 * GlobalExceptionHandler KHÔNG hứng được exception trong Filter.
 * Thay vào đó, SecurityConfig phải cấu hình AuthenticationEntryPoint để xử lý.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /**
     * Các endpoint xác thực công khai không sử dụng Access Token từ Cookie.
     * Bỏ qua bước parse JWT để tránh Cookie cũ (hết hạn hoặc lệch tokenVersion sau khi đổi mật khẩu)
     * chặn người dùng đăng nhập lại, đăng ký, làm mới token hoặc đặt lại mật khẩu.
     */
    private static final Set<String> STATELESS_AUTH_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/send-otp",
            "/api/auth/register/send-otp",
            "/api/auth/reset-password",
            "/api/auth/refresh"
    );

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;
    private final CookieProperties cookieProperties;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String requestUri = request.getRequestURI();
        if (STATELESS_AUTH_PATHS.contains(requestUri)) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        String token = extractTokenFromCookie(request, cookieProperties.getAccessTokenName());
        if (token == null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        if (token == null) {
            // Không có Cookie → tiếp tục filter chain.
            // Request yêu cầu auth sẽ bị SecurityConfig từ chối sau.
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtTokenProvider.parseAccessToken(token);

            Long userId = jwtTokenProvider.getUserId(claims);
            Integer tokenVersion = jwtTokenProvider.getVersion(claims);
            String role = jwtTokenProvider.getRole(claims);

            // Nạp User kèm TargetProfile để @AuthenticationPrincipal có sẵn dữ liệu mục tiêu AIM (tránh LazyInitializationException)
            User user = userRepository.findWithTargetProfileById(userId)
                    .orElseThrow(() -> new BaseException(ErrorCode.TOKEN_INVALID));

            if (!user.getTokenVersion().equals(tokenVersion)) {
                throw new BaseException(ErrorCode.TOKEN_VERSION_MISMATCH);
            }

            // SECURITY: Chặn ngay lập tức nếu tài khoản đã bị Admin khóa (isActive = false) trong lúc token vẫn còn hạn
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                throw new BaseException(ErrorCode.USER_IS_LOCKED, "Tài khoản của bạn đã bị khóa");
            }

            // Tạo Authority từ role claim. ROLE_ prefix theo chuẩn Spring Security.
            // Lưu ý: Khi ADMIN thay đổi role của user, phải tăng tokenVersion để
            // vô hiệu hóa token cũ còn chứa role cũ — tránh leo thang quyền.
            List<SimpleGrantedAuthority> authorities = List.of(
                    new SimpleGrantedAuthority("ROLE_" + role)
            );

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(user, null, authorities);

            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (BaseException ex) {
            // Với /api/auth/logout hoặc API công khai GET /api/public/**, không chặn 401 khi Cookie cũ hết hạn
            if ("/api/auth/logout".equals(requestUri) || requestUri.startsWith("/api/public/")) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            // Ghi log và trả lỗi 401 trực tiếp từ Filter.
            // Không thể dùng GlobalExceptionHandler ở đây vì nằm ngoài DispatcherServlet.
            log.warn("[AUTH FILTER] {} - {}: {}", request.getRequestURI(), ex.getErrorCode().getCode(), ex.getMessage());
            SecurityContextHolder.clearContext();
            response.setStatus(ex.getStatus().value());
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(buildErrorJson(ex));
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Đọc giá trị Cookie theo tên.
     *
     * @return token string nếu tìm thấy, null nếu không có.
     */
    private String extractTokenFromCookie(HttpServletRequest request, String cookieName) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies())
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    /**
     * Tạo JSON error response đơn giản để ghi thẳng vào HttpServletResponse.
     * Không dùng ErrorResponse builder để tránh dependency phức tạp trong Filter.
     */
    private String buildErrorJson(BaseException ex) {
        return String.format(
                "{\"status\":%d,\"error\":\"%s\",\"code\":\"%s\",\"message\":\"%s\"}",
                ex.getStatus().value(),
                ex.getStatus().name(),
                ex.getErrorCode().getCode(),
                ex.getMessage()
        );
    }
}
