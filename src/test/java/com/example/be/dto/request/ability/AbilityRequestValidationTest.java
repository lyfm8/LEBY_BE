package com.example.be.dto.request.ability;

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
 * Unit tests kiểm chứng giới hạn độ dài tên và mô tả bắt buộc của AbilityRequest
 * khớp với ràng buộc độ dài cột abilities.name (150 ký tự).
 */
class AbilityRequestValidationTest {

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
    void name_exceeding150Characters_shouldFailValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("A".repeat(151))
                .description("Mô tả hợp lệ cho năng lực")
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Tên năng lực phải từ 2 đến 150 ký tự");
    }

    @Test
    void name_shorterThan2Characters_shouldFailValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("A")
                .description("Mô tả hợp lệ cho năng lực")
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Tên năng lực phải từ 2 đến 150 ký tự");
    }

    @Test
    void name_exactly150Characters_shouldPassValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("A".repeat(150))
                .description("Mô tả hợp lệ cho năng lực")
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void description_blank_shouldFailValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("Identifying Actions")
                .description("   ")
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Mô tả năng lực không được để trống");
    }

    @Test
    void description_exceeding200Characters_shouldFailValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("Identifying Actions")
                .description("A".repeat(201))
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Mô tả năng lực không được vượt quá 200 ký tự");
    }

    @Test
    void description_exactly200Characters_shouldPassValidation() {
        AbilityRequest request = AbilityRequest.builder()
                .name("Identifying Actions")
                .description("A".repeat(200))
                .build();

        Set<ConstraintViolation<AbilityRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }
}
