package com.example.be.dto.request.content;

import com.example.be.enums.ability.ESection;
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
 * Unit tests kiểm chứng giới hạn độ dài tên của PartRequest
 * khớp với ràng buộc cột parts.name (150 ký tự).
 */
class PartRequestValidationTest {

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
        PartRequest request = PartRequest.builder()
                .name("P".repeat(151))
                .description("Mô tả phần thi")
                .sections(ESection.LISTENING)
                .build();

        Set<ConstraintViolation<PartRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Tên phần thi phải từ 2 đến 150 ký tự");
    }

    @Test
    void name_exactly150Characters_shouldPassValidation() {
        PartRequest request = PartRequest.builder()
                .name("P".repeat(150))
                .description("Mô tả phần thi")
                .sections(ESection.READING)
                .build();

        Set<ConstraintViolation<PartRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }
}
