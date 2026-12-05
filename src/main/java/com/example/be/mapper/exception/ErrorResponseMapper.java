package com.example.be.mapper.exception;

import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mapper tập trung chuyển đổi các ngoại lệ (Exception) sang DTO {@link ErrorResponse} thống nhất.
 * Giúp tách bạch logic ánh xạ dữ liệu lỗi khỏi GlobalExceptionHandler.
 */
@Component
public class ErrorResponseMapper {

    private static final String CODE_VALIDATION_FAILED = "VALIDATION_FAILED";
    private static final String MSG_VALIDATION_FAILED = "Validation failed";
    private static final String DEFAULT_PARAMETER_NAME = "parameter";
    private static final String CODE_TYPE_MISMATCH = "TYPE_MISMATCH";
    private static final String UNKNOWN_TYPE = "unknown";

    /**
     * Ánh xạ ngoại lệ nghiệp vụ {@link BaseException} sang {@link ErrorResponse}.
     *
     * @param ex   Ngoại lệ nghiệp vụ chứa ErrorCode, HttpStatus và thông báo chi tiết
     * @param path Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} hoàn chỉnh, hoặc {@code null} nếu {@code ex} là null
     */
    public ErrorResponse toErrorResponse(BaseException ex, String path) {
        if (ex == null) {
            return null;
        }
        return buildErrorResponse(
                ex.getStatus(),
                ex.getErrorCode().getCode(),
                ex.getMessage(),
                path,
                null
        );
    }

    /**
     * Khởi tạo {@link ErrorResponse} cho các lỗi hệ thống hoặc lỗi HTTP không kèm danh sách field errors.
     *
     * @param status  Mã trạng thái HTTP trả về cho client
     * @param code    Mã định danh lỗi thống nhất (error code)
     * @param message Thông điệp lỗi thân thiện với người dùng
     * @param path    Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} không chứa trường {@code errors}
     */
    public ErrorResponse toErrorResponse(HttpStatus status, String code, String message, String path) {
        return buildErrorResponse(status, code, message, path, null);
    }

    /**
     * Ánh xạ lỗi validate {@code @RequestBody} ({@link MethodArgumentNotValidException}) sang {@link ErrorResponse}.
     *
     * @param ex   Ngoại lệ chứa danh sách lỗi từng trường dữ liệu từ BindingResult
     * @param path Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} kèm bản đồ {@code errors} theo từng tên field
     */
    public ErrorResponse toValidationErrorResponse(MethodArgumentNotValidException ex, String path) {
        if (ex == null) {
            return null;
        }
        // Dùng LinkedHashMap để giữ nguyên thứ tự các field lỗi khi serialize JSON
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.put(error.getField(), error.getDefaultMessage())
        );

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_VALIDATION_FAILED,
                MSG_VALIDATION_FAILED,
                path,
                fieldErrors
        );
    }

    /**
     * Ánh xạ lỗi vi phạm ràng buộc {@code @Validated} trên tham số ({@link ConstraintViolationException})
     * sang {@link ErrorResponse}.
     *
     * @param ex   Ngoại lệ chứa tập các ConstraintViolation
     * @param path Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} kèm bản đồ {@code errors} với tên field rút gọn
     */
    public ErrorResponse toValidationErrorResponse(ConstraintViolationException ex, String path) {
        if (ex == null) {
            return null;
        }
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String field = violation.getPropertyPath().toString();
            // Bỏ tiền tố tên method (vd: "getUser.id" -> "id") để FE map lỗi trực tiếp vào đúng field
            if (field.contains(".")) {
                field = field.substring(field.lastIndexOf('.') + 1);
            }
            fieldErrors.put(field, violation.getMessage());
        }

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_VALIDATION_FAILED,
                MSG_VALIDATION_FAILED,
                path,
                fieldErrors
        );
    }

    /**
     * Ánh xạ lỗi validate tham số phương thức Controller ({@link HandlerMethodValidationException})
     * sang {@link ErrorResponse}.
     *
     * @param ex   Ngoại lệ validate tham số phương thức trong Spring 6 / Spring Boot 3+
     * @param path Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} kèm bản đồ {@code errors} theo tên tham số
     */
    public ErrorResponse toValidationErrorResponse(HandlerMethodValidationException ex, String path) {
        if (ex == null) {
            return null;
        }
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            String resolvedKey = paramName != null ? paramName : DEFAULT_PARAMETER_NAME;
            result.getResolvableErrors().forEach(error ->
                    fieldErrors.put(resolvedKey, error.getDefaultMessage())
            );
        });

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_VALIDATION_FAILED,
                MSG_VALIDATION_FAILED,
                path,
                fieldErrors
        );
    }

    /**
     * Ánh xạ lỗi sai kiểu dữ liệu trên {@code @PathVariable} / {@code @RequestParam}
     * ({@link MethodArgumentTypeMismatchException}) sang {@link ErrorResponse}.
     *
     * @param ex   Ngoại lệ chứa tên tham số và kiểu dữ liệu kỳ vọng
     * @param path Đường dẫn URI của request phát sinh lỗi
     * @return DTO {@link ErrorResponse} với mã {@code TYPE_MISMATCH}
     */
    public ErrorResponse toTypeMismatchErrorResponse(MethodArgumentTypeMismatchException ex, String path) {
        if (ex == null) {
            return null;
        }
        String requiredTypeName = ex.getRequiredType() != null
                ? ex.getRequiredType().getSimpleName()
                : UNKNOWN_TYPE;
        String message = String.format(
                "Parameter '%s' should be of type '%s'",
                ex.getName(),
                requiredTypeName
        );

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                CODE_TYPE_MISMATCH,
                message,
                path,
                null
        );
    }

    private ErrorResponse buildErrorResponse(
            HttpStatus status,
            String code,
            String message,
            String path,
            Map<String, String> errors) {
        return ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.name())
                .code(code)
                .message(message)
                .path(path)
                .errors(errors)
                .build();
    }
}
