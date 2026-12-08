package com.example.be.security;

import com.example.be.entity.user.User;
import com.example.be.enums.user.ERole;
import com.example.be.repository.user.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests cho JwtAuthenticationFilter đảm bảo cookie cũ lệch tokenVersion
 * không chặn người dùng đăng nhập lại nhưng vẫn chặn các API yêu cầu xác thực.
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CookieProperties cookieProperties;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilterInternal_loginWithStaleCookie_shouldBypassJwtValidation() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setCookies(new Cookie("accessToken", "stale-token-after-password-change"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verify(jwtTokenProvider, never()).parseAccessToken("stale-token-after-password-change");
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doFilterInternal_protectedEndpointWithMismatchedTokenVersion_shouldReturn401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users/profile");
        request.setCookies(new Cookie("accessToken", "old-version-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        Claims claims = mock(Claims.class);
        User user = new User();
        user.setId(10L);
        user.setTokenVersion(2);
        user.setIsActive(true);
        user.setRole(ERole.STUDENT);

        when(cookieProperties.getAccessTokenName()).thenReturn("accessToken");
        when(jwtTokenProvider.parseAccessToken("old-version-token")).thenReturn(claims);
        when(jwtTokenProvider.getUserId(claims)).thenReturn(10L);
        when(jwtTokenProvider.getVersion(claims)).thenReturn(1);
        when(jwtTokenProvider.getRole(claims)).thenReturn("STUDENT");
        when(userRepository.findWithTargetProfileById(10L)).thenReturn(Optional.of(user));

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        verify(filterChain, never()).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("TOKEN_VERSION_MISMATCH");
    }

    @Test
    void doFilterInternal_logoutWithMismatchedTokenVersion_shouldClearContextAndContinue() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/logout");
        request.setCookies(new Cookie("accessToken", "old-version-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        Claims claims = mock(Claims.class);
        User user = new User();
        user.setId(10L);
        user.setTokenVersion(2);
        user.setIsActive(true);
        user.setRole(ERole.STUDENT);

        when(cookieProperties.getAccessTokenName()).thenReturn("accessToken");
        when(jwtTokenProvider.parseAccessToken("old-version-token")).thenReturn(claims);
        when(jwtTokenProvider.getUserId(claims)).thenReturn(10L);
        when(jwtTokenProvider.getVersion(claims)).thenReturn(1);
        when(jwtTokenProvider.getRole(claims)).thenReturn("STUDENT");
        when(userRepository.findWithTargetProfileById(10L)).thenReturn(Optional.of(user));

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
