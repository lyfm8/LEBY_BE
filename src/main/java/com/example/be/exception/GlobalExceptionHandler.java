package com.example.be.exception;

import com.example.be.mapper.exception.ErrorResponseMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Xử lý tập trung tất cả exception trong hệ thống.
 *
 * Thứ tự ưu tiên xử lý:
 * 1. BaseException (application / business exception duy nhất)
 * 2. Spring MVC validation exceptions
 * 3. Spring Data / JPA exceptions
 * 4. Generic fallback (Exception)
 *
 * Không expose stack trace, SQL, hoặc thông tin nhạy cảm cho client.
 * Toàn bộ logic dựng DTO {@link ErrorResponse} được ủy quyền cho {@link ErrorResponseMapper}.
 *
 * Kiến trúc exception:
 * <pre>
 *   BaseException               → application / business exception
 *   Spring Validation Exception → GlobalExceptionHandler
 *   Spring MVC Exception        → GlobalExceptionHandler
 *   Database Exception          → GlobalExceptionHandler
 *   Unknown Exception           → Generic Exception Handler (500)
 * </pre>
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String CODE_MESSAGE_NOT_READABLE = "MESSAGE_NOT_READABLE";
    private static final String MSG_MESSAGE_NOT_READABLE = "Request body bị định dạng sai hoặc không thể đọc được";

    private static final String CODE_DATA_INTEGRITY_VIOLATION = "DATA_INTEGRITY_VIOLATION";
    private static final String MSG_DATA_INTEGRITY_VIOLATION = "Request xung đột với trạng thái hiện tại của tài nguyên";

    private static final String CODE_FILE_TOO_LARGE = "FILE_TOO_LARGE";
    private static final String MSG_FILE_TOO_LARGE = "Dung lượng tệp tải lên vượt quá giới hạn tối đa 20MB";

    private static final String CODE_RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    private static final String MSG_ENDPOINT_NOT_FOUND_PREFIX = "Không tìm thấy đường dẫn: ";

    private static final String CODE_INTERNAL_SERVER_ERROR = "INTERNAL_SERVER_ERROR";
    private static final String MSG_INTERNAL_SERVER_ERROR = "Lỗi không xác định.";

    private final ErrorResponseMapper errorResponseMapper;

    // -----------------------------------------------------------------------
    // 1. BaseException — Application / Business Exception
    // -----------------------------------------------------------------------

    /**
     * Xử lý tất cả BaseException được throw trong application.
     * Lấy HTTP status, error code và message từ {@link ErrorCode}.
     *
     * Response format:
     * {
     *   "timestamp": "...",
     *   "status": 404,
     *   "error": "NOT_FOUND",
     *   "code": "RESOURCE_NOT_FOUND",
     *   "message": "User with id 1 was not found",
     *   "path": "/api/users/1"
     * }
     */
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ErrorResponse> handleBaseException(
            BaseException ex,
            HttpServletRequest request) {

        log.warn(
                "[{}] {} - {}",
                ex.getStatus().value(),
                request.getRequestURI(),
                ex.getMessage()
        );

        ErrorResponse body = errorResponseMapper.toErrorResponse(ex, request.getRequestURI());
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    // -----------------------------------------------------------------------
    // 2. Spring MVC Validation Exceptions
    // -----------------------------------------------------------------------

    /**
     * Xử lý @Valid / @Validated thất bại trên @RequestBody.
     * Trả về danh sách lỗi theo từng field.
     *
     * Yêu cầu dependency: spring-boot-starter-validation
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        ErrorResponse body = errorResponseMapper.toValidationErrorResponse(ex, request.getRequestURI());
        log.warn("[400] {} - Validation failed: {}", request.getRequestURI(), body.getErrors());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Xử lý @Validated thất bại trên @RequestParam / @PathVariable.
     * Yêu cầu dependency: spring-boot-starter-validation
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request) {

        ErrorResponse body = errorResponseMapper.toValidationErrorResponse(ex, request.getRequestURI());
        log.warn("[400] {} - Constraint violation: {}", request.getRequestURI(), body.getErrors());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Xử lý lỗi validate tham số phương thức Controller trong Spring 6 / Spring Boot 3+.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleHandlerMethodValidation(
            HandlerMethodValidationException ex,
            HttpServletRequest request) {

        ErrorResponse body = errorResponseMapper.toValidationErrorResponse(ex, request.getRequestURI());
        log.warn("[400] {} - Handler method validation failed: {}", request.getRequestURI(), body.getErrors());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Xử lý type mismatch trên @PathVariable / @RequestParam.
     * Ví dụ: truyền "abc" cho param kiểu Long.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {

        ErrorResponse body = errorResponseMapper.toTypeMismatchErrorResponse(ex, request.getRequestURI());
        log.warn("[400] {} - Type mismatch: {}", request.getRequestURI(), body.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Xử lý request body không đọc được (JSON malformed, sai kiểu dữ liệu).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex,
            HttpServletRequest request) {

        log.warn("[400] {} - Message not readable: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_MESSAGE_NOT_READABLE,
                MSG_MESSAGE_NOT_READABLE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    // -----------------------------------------------------------------------
    // 3. Database / JPA Exceptions
    // -----------------------------------------------------------------------

    /**
     * Xử lý vi phạm unique constraint hoặc foreign key ở tầng DB.
     * Không expose thông tin DB (table name, column name, SQL query).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request) {

        log.error("[409] {} - Data integrity violation: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.CONFLICT,
                CODE_DATA_INTEGRITY_VIOLATION,
                MSG_DATA_INTEGRITY_VIOLATION,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /**
     * Xử lý trường hợp tệp tin tải lên vượt quá giới hạn dung lượng Multipart (tối đa 20MB).
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException ex,
            HttpServletRequest request) {

        log.warn("[400] {} - Upload file size exceeded: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_FILE_TOO_LARGE,
                MSG_FILE_TOO_LARGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Xử lý khi request gọi vào endpoint không tồn tại trong hệ thống (Spring Boot 3+).
     * Tránh việc ngoại lệ NoResourceFoundException bị fallback 500 nuốt thành lỗi máy chủ.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(
            NoResourceFoundException ex,
            HttpServletRequest request) {

        log.warn("[404] {} - Endpoint not found: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.NOT_FOUND,
                CODE_RESOURCE_NOT_FOUND,
                MSG_ENDPOINT_NOT_FOUND_PREFIX + request.getRequestURI(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * Xử lý lỗi phân quyền (@PreAuthorize / AccessDeniedException) để trả HTTP 403 chuẩn xác
     * thay vì rơi xuống fallback Exception 500.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request) {

        log.warn("[403] {} - Access denied: {}", request.getRequestURI(), ex.getMessage());

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.FORBIDDEN,
                ErrorCode.FORBIDDEN.getCode(),
                "Bạn không có quyền thực hiện thao tác này",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    // -----------------------------------------------------------------------
    // 4. Fallback - Generic Exception
    // -----------------------------------------------------------------------

    /**
     * Fallback cho tất cả exception không được xử lý ở trên.
     * Trả về 500 Internal Server Error.
     * Không expose stack trace hoặc internal error message cho client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex,
            HttpServletRequest request) {

        log.error("[500] {} - Unexpected error: {}", request.getRequestURI(), ex.getMessage(), ex);

        ErrorResponse body = errorResponseMapper.toErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                CODE_INTERNAL_SERVER_ERROR,
                MSG_INTERNAL_SERVER_ERROR,
                request.getRequestURI()
        );
        return ResponseEntity.internalServerError().body(body);
    }
}
