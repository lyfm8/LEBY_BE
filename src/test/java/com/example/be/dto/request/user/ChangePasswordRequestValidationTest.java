package com.example.be.dto.request.user;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests kiểm chứng quy tắc độ mạnh và giới hạn độ dài mật khẩu của ChangePasswordRequest
 * đảm bảo đồng bộ hoàn toàn với quy tắc đăng ký tài khoản (UC01).
 */
class ChangePasswordRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDownValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @Test
    void newPassword_missingUppercaseOrLetters_shouldFailValidation() {
        ChangePasswordRequest digitsOnly = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword("12345678")
                .confirmPassword("12345678")
                .build();

        Set<ConstraintViolation<ChangePasswordRequest>> violations = validator.validate(digitsOnly);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Mật khẩu mới phải chứa ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số");
    }

    @Test
    void newPassword_missingDigit_shouldFailValidation() {
        ChangePasswordRequest noDigit = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword("Abcdefgh")
                .confirmPassword("Abcdefgh")
                .build();

        Set<ConstraintViolation<ChangePasswordRequest>> violations = validator.validate(noDigit);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Mật khẩu mới phải chứa ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số");
    }

    @Test
    void newPassword_exceeding72Characters_shouldFailValidation() {
        String longPass = "Aa1" + "a".repeat(97);
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword(longPass)
                .confirmPassword(longPass)
                .build();

        Set<ConstraintViolation<ChangePasswordRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Mật khẩu mới phải từ 8 đến 72 ký tự");
    }

    @Test
    void newPassword_matchingRegistrationStrengthRules_shouldPassValidation() {
        ChangePasswordRequest validRequest = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword("NewPass123")
                .confirmPassword("NewPass123")
                .build();

        Set<ConstraintViolation<ChangePasswordRequest>> violations = validator.validate(validRequest);

        assertThat(violations).isEmpty();
    }
}
