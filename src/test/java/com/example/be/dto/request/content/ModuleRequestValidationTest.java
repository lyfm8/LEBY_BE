package com.example.be.dto.request.content;

import com.example.be.enums.content.EModuleStatus;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests kiểm chứng tính đồng bộ của các thông báo lỗi validation trên
 * CreateModuleRequest, UpdateModuleRequest và UpdateModuleThresholdsRequest.
 */
class ModuleRequestValidationTest {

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
    void createAndUpdateModule_shortTitle_shouldShareSameVietnameseErrorMessage() {
        CreateModuleRequest createReq = CreateModuleRequest.builder()
                .title("A")
                .type("THEORY")
                .sequence(1)
                .status(EModuleStatus.DRAFT)
                .defaultPassScore(65)
                .requiredCompletionRate(80)
                .abilityIds(List.of(1L))
                .build();

        UpdateModuleRequest updateReq = UpdateModuleRequest.builder()
                .title("A")
                .type("THEORY")
                .sequence(1)
                .status(EModuleStatus.DRAFT)
                .defaultPassScore(65)
                .requiredCompletionRate(80)
                .abilityIds(List.of(1L))
                .build();

        Set<ConstraintViolation<CreateModuleRequest>> createViolations = validator.validate(createReq);
        Set<ConstraintViolation<UpdateModuleRequest>> updateViolations = validator.validate(updateReq);

        assertThat(createViolations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Tên mô-đun phải từ 2 đến 200 ký tự");
        assertThat(updateViolations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Tên mô-đun phải từ 2 đến 200 ký tự");
    }

    @Test
    void createAndUpdateModule_emptyAbilities_shouldFailWithUnifiedMessage() {
        CreateModuleRequest createReq = CreateModuleRequest.builder()
                .title("TOEIC Part 1")
                .type("THEORY")
                .sequence(1)
                .status(EModuleStatus.DRAFT)
                .defaultPassScore(65)
                .requiredCompletionRate(80)
                .abilityIds(Collections.emptyList())
                .build();

        Set<ConstraintViolation<CreateModuleRequest>> violations = validator.validate(createReq);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("Vui lòng chọn ít nhất một năng lực mục tiêu");
    }

    @Test
    void updateModuleThresholds_outOfRange_shouldFailWithUnifiedMessages() {
        UpdateModuleThresholdsRequest req = UpdateModuleThresholdsRequest.builder()
                .defaultPassScore(40)
                .requiredCompletionRate(105)
                .build();

        Set<ConstraintViolation<UpdateModuleThresholdsRequest>> violations = validator.validate(req);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains(
                        "Điểm đỗ mặc định tối thiểu là 50",
                        "Tỷ lệ hoàn thành tối đa là 100%"
                );
    }
}
