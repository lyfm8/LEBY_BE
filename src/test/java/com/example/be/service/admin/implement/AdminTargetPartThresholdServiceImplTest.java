package com.example.be.service.admin.implement;

import com.example.be.dto.request.setting.CreateTargetPartThresholdRequest;
import com.example.be.dto.request.setting.UpdateTargetPartThresholdRequest;
import com.example.be.dto.response.setting.TargetPartThresholdResponse;
import com.example.be.entity.content.Part;
import com.example.be.entity.setting.TargetPartThreshold;
import com.example.be.entity.user.TargetProfile;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.mapper.setting.TargetPartThresholdMapper;
import com.example.be.repository.content.PartRepository;
import com.example.be.repository.setting.TargetPartThresholdRepository;
import com.example.be.repository.user.TargetProfileRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests kiểm chứng quy tắc thứ tự nghiêm ngặt Ngưỡng mất gốc < Ngưỡng cận chuẩn < Ngưỡng đạt chuẩn (A08).
 */
@ExtendWith(MockitoExtension.class)
class AdminTargetPartThresholdServiceImplTest {

    @Mock
    private TargetPartThresholdRepository thresholdRepo;

    @Mock
    private TargetProfileRepository profileRepo;

    @Mock
    private PartRepository partRepo;

    private AdminTargetPartThresholdServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminTargetPartThresholdServiceImpl(
                thresholdRepo,
                profileRepo,
                partRepo,
                new TargetPartThresholdMapper()
        );
    }

    @Test
    void createThreshold_whenConfirmingEqualsPass_shouldThrowBadRequest() {
        CreateTargetPartThresholdRequest request = CreateTargetPartThresholdRequest.builder()
                .targetProfileId(1L)
                .partId(1L)
                .passScore(55.0f)
                .confirmingScore(55.0f)
                .fullPartThreshold(35.0f)
                .build();

        assertThatThrownBy(() -> service.createThreshold(request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));

        verify(thresholdRepo, never()).save(any());
    }

    @Test
    void createThreshold_whenFullPartEqualsConfirming_shouldThrowBadRequest() {
        CreateTargetPartThresholdRequest request = CreateTargetPartThresholdRequest.builder()
                .targetProfileId(1L)
                .partId(1L)
                .passScore(75.0f)
                .confirmingScore(40.0f)
                .fullPartThreshold(40.0f)
                .build();

        assertThatThrownBy(() -> service.createThreshold(request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));

        verify(thresholdRepo, never()).save(any());
    }

    @Test
    void updateThreshold_whenConfirmingGreaterThanPass_shouldThrowBadRequest() {
        UpdateTargetPartThresholdRequest request = UpdateTargetPartThresholdRequest.builder()
                .passScore(55.0f)
                .confirmingScore(60.0f)
                .fullPartThreshold(35.0f)
                .build();

        assertThatThrownBy(() -> service.updateThreshold(10L, request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> {
                    BaseException baseEx = (BaseException) ex;
                    assertThat(baseEx.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(baseEx.getMessage()).isEqualTo("Ngưỡng cận chuẩn phải nhỏ hơn Ngưỡng đạt chuẩn.");
                    assertThat(baseEx.getMessage()).doesNotContain("confirmingScore", "passScore", "fullPartThreshold");
                });

        verify(thresholdRepo, never()).save(any());
    }

    @Test
    void createThreshold_withStrictlyIncreasingOrder_shouldSaveSuccessfully() {
        CreateTargetPartThresholdRequest request = CreateTargetPartThresholdRequest.builder()
                .targetProfileId(1L)
                .partId(2L)
                .passScore(80.0f)
                .confirmingScore(60.0f)
                .fullPartThreshold(35.0f)
                .build();

        TargetProfile profile = new TargetProfile();
        profile.setId(1L);
        profile.setTargetTotalScore(650);

        Part part = new Part();
        part.setId(2L);
        part.setName("Part 2");

        when(thresholdRepo.existsByTargetProfileIdAndPartId(1L, 2L)).thenReturn(false);
        when(profileRepo.findById(1L)).thenReturn(Optional.of(profile));
        when(partRepo.findById(2L)).thenReturn(Optional.of(part));
        when(thresholdRepo.save(any(TargetPartThreshold.class))).thenAnswer(inv -> {
            TargetPartThreshold entity = inv.getArgument(0);
            entity.setId(99L);
            return entity;
        });

        TargetPartThresholdResponse response = service.createThreshold(request);

        assertThat(response.getId()).isEqualTo(99L);
        assertThat(response.getPassScore()).isEqualTo(80.0f);
        assertThat(response.getConfirmingScore()).isEqualTo(60.0f);
        assertThat(response.getFullPartThreshold()).isEqualTo(35.0f);
    }

    @Test
    void requestValidation_withOutOfRangeBoundaryValues_shouldReturnVietnameseRangeMessages() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            CreateTargetPartThresholdRequest invalidRequest = CreateTargetPartThresholdRequest.builder()
                    .targetProfileId(1L)
                    .partId(1L)
                    .passScore(101.0f)
                    .confirmingScore(-1.0f)
                    .fullPartThreshold(-0.5f)
                    .build();

            Set<ConstraintViolation<CreateTargetPartThresholdRequest>> violations = validator.validate(invalidRequest);

            assertThat(violations)
                    .extracting(ConstraintViolation::getMessage)
                    .contains(
                            "Ngưỡng đạt chuẩn phải nằm trong khoảng từ 0% đến 100%",
                            "Ngưỡng cận chuẩn phải nằm trong khoảng từ 0% đến 100%",
                            "Ngưỡng mất gốc phải nằm trong khoảng từ 0% đến 100%"
                    );
        }
    }
}
