package com.example.be.exception;

import com.example.be.mapper.exception.ErrorResponseMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test cho {@link GlobalExceptionHandler}, đảm bảo lỗi phân quyền {@link AccessDeniedException}
 * luôn trả về HTTP 403 FORBIDDEN thay vì bị nuốt thành 500.
 */
@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private ErrorResponseMapper errorResponseMapper;

    @InjectMocks
    private GlobalExceptionHandler handler;

    @Test
    void handleAccessDenied_returns403Forbidden() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/admin/exams");

        ErrorResponse expectedBody = ErrorResponse.builder()
                .code(ErrorCode.FORBIDDEN.getCode())
                .message("Bạn không có quyền thực hiện thao tác này")
                .path("/api/admin/exams")
                .build();
        when(errorResponseMapper.toErrorResponse(
                HttpStatus.FORBIDDEN,
                ErrorCode.FORBIDDEN.getCode(),
                "Bạn không có quyền thực hiện thao tác này",
                "/api/admin/exams"
        )).thenReturn(expectedBody);

        ResponseEntity<ErrorResponse> response = handler.handleAccessDenied(
                new AccessDeniedException("Access Denied"),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo("FORBIDDEN");
    }
}
