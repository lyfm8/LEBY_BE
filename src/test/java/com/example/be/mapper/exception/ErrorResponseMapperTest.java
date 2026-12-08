package com.example.be.mapper.exception;

import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.exception.ErrorResponse;
import com.example.be.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test cho {@link ErrorResponseMapper} và sự ủy quyền từ {@link GlobalExceptionHandler}.
 */
class ErrorResponseMapperTest {

    private final ErrorResponseMapper mapper = new ErrorResponseMapper();

    @Test
    void toErrorResponse_fromBaseException_mapsAllFieldsAndNullErrors() {
        BaseException ex = new BaseException(ErrorCode.OTP_INVALID, "Mã OTP không chính xác. Bạn còn 4 lần thử.");

        ErrorResponse response = mapper.toErrorResponse(ex, "/api/auth/reset-password");

        assertThat(response).isNotNull();
        assertThat(response.getTimestamp()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(response.getError()).isEqualTo(HttpStatus.BAD_REQUEST.name());
        assertThat(response.getCode()).isEqualTo(ErrorCode.OTP_INVALID.getCode());
        assertThat(response.getMessage()).isEqualTo("Mã OTP không chính xác. Bạn còn 4 lần thử.");
        assertThat(response.getPath()).isEqualTo("/api/auth/reset-password");
        assertThat(response.getErrors()).isNull();
    }

    @Test
    void toErrorResponse_whenBaseExceptionIsNull_returnsNull() {
        assertThat(mapper.toErrorResponse((BaseException) null, "/api/test")).isNull();
    }

    @Test
    void toErrorResponse_fromStatusAndMetadata_mapsCorrectly() {
        ErrorResponse response = mapper.toErrorResponse(
                HttpStatus.CONFLICT,
                "DATA_INTEGRITY_VIOLATION",
                "The request conflicts with the current state of the resource",
                "/api/users"
        );

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getError()).isEqualTo("CONFLICT");
        assertThat(response.getCode()).isEqualTo("DATA_INTEGRITY_VIOLATION");
        assertThat(response.getMessage()).isEqualTo("The request conflicts with the current state of the resource");
        assertThat(response.getPath()).isEqualTo("/api/users");
        assertThat(response.getErrors()).isNull();
    }

    @Test
    void toValidationErrorResponse_fromMethodArgumentNotValid_extractsFieldErrors() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "resetRequest");
        bindingResult.addError(new FieldError("resetRequest", "email", "Email không hợp lệ"));
        bindingResult.addError(new FieldError("resetRequest", "otp", "OTP phải gồm 6 chữ số"));

        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(bindingResult);

        ErrorResponse response = mapper.toValidationErrorResponse(ex, "/api/auth/reset-password");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getCode()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getMessage()).isEqualTo("Validation failed");
        assertThat(response.getErrors())
                .containsEntry("email", "Email không hợp lệ")
                .containsEntry("otp", "OTP phải gồm 6 chữ số");
    }

    @Test
    void toValidationErrorResponse_fromConstraintViolation_stripsMethodPrefix() {
        ConstraintViolation<?> violationWithPrefix = mock(ConstraintViolation.class);
        Path pathWithPrefix = mock(Path.class);
        when(pathWithPrefix.toString()).thenReturn("getUserById.userId");
        when(violationWithPrefix.getPropertyPath()).thenReturn(pathWithPrefix);
        when(violationWithPrefix.getMessage()).thenReturn("must be positive");

        ConstraintViolation<?> violationBare = mock(ConstraintViolation.class);
        Path barePath = mock(Path.class);
        when(barePath.toString()).thenReturn("page");
        when(violationBare.getPropertyPath()).thenReturn(barePath);
        when(violationBare.getMessage()).thenReturn("must be >= 0");

        ConstraintViolationException ex = new ConstraintViolationException(Set.of(violationWithPrefix, violationBare));

        ErrorResponse response = mapper.toValidationErrorResponse(ex, "/api/users");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getCode()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getErrors())
                .containsEntry("userId", "must be positive")
                .containsEntry("page", "must be >= 0");
    }

    @Test
    void toValidationErrorResponse_fromHandlerMethodValidation_usesFallbackWhenParamNameNull() {
        ParameterValidationResult namedResult = mock(ParameterValidationResult.class);
        MethodParameter namedParam = mock(MethodParameter.class);
        MessageSourceResolvable namedError = mock(MessageSourceResolvable.class);
        when(namedParam.getParameterName()).thenReturn("size");
        when(namedError.getDefaultMessage()).thenReturn("must be <= 100");
        when(namedResult.getMethodParameter()).thenReturn(namedParam);
        when(namedResult.getResolvableErrors()).thenReturn(List.of(namedError));

        ParameterValidationResult unnamedResult = mock(ParameterValidationResult.class);
        MethodParameter unnamedParam = mock(MethodParameter.class);
        MessageSourceResolvable unnamedError = mock(MessageSourceResolvable.class);
        when(unnamedParam.getParameterName()).thenReturn(null);
        when(unnamedError.getDefaultMessage()).thenReturn("must not be blank");
        when(unnamedResult.getMethodParameter()).thenReturn(unnamedParam);
        when(unnamedResult.getResolvableErrors()).thenReturn(List.of(unnamedError));

        HandlerMethodValidationException ex = mock(HandlerMethodValidationException.class);
        when(ex.getParameterValidationResults()).thenReturn(List.of(namedResult, unnamedResult));

        ErrorResponse response = mapper.toValidationErrorResponse(ex, "/api/items");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getCode()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getErrors())
                .containsEntry("size", "must be <= 100")
                .containsEntry("parameter", "must not be blank");
    }

    @Test
    void toTypeMismatchErrorResponse_formatsKnownAndUnknownRequiredTypes() {
        MethodArgumentTypeMismatchException knownTypeEx = mock(MethodArgumentTypeMismatchException.class);
        when(knownTypeEx.getName()).thenReturn("id");
        when(knownTypeEx.getRequiredType()).thenAnswer(inv -> Long.class);

        ErrorResponse knownResp = mapper.toTypeMismatchErrorResponse(knownTypeEx, "/api/users/abc");
        assertThat(knownResp.getStatus()).isEqualTo(400);
        assertThat(knownResp.getCode()).isEqualTo("TYPE_MISMATCH");
        assertThat(knownResp.getMessage()).isEqualTo("Parameter 'id' should be of type 'Long'");

        MethodArgumentTypeMismatchException unknownTypeEx = mock(MethodArgumentTypeMismatchException.class);
        when(unknownTypeEx.getName()).thenReturn("filter");
        when(unknownTypeEx.getRequiredType()).thenReturn(null);

        ErrorResponse unknownResp = mapper.toTypeMismatchErrorResponse(unknownTypeEx, "/api/users");
        assertThat(unknownResp.getMessage()).isEqualTo("Parameter 'filter' should be of type 'unknown'");
    }

    @Test
    void globalExceptionHandler_delegatesToErrorResponseMapper() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(mapper);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/auth/reset-password");

        ResponseEntity<ErrorResponse> response = handler.handleBaseException(
                new BaseException(ErrorCode.OTP_NOT_FOUND),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo("OTP_NOT_FOUND");
        assertThat(response.getBody().getPath()).isEqualTo("/api/auth/reset-password");
    }
}
