package com.example.be.mapper.mockexam;

import com.example.be.dto.response.diagnostic.AbilityRadarResponse;
import com.example.be.dto.response.diagnostic.PartAbilityBreakdownResponse;
import com.example.be.dto.response.mockexam.MockExamPartComparisonItem;
import com.example.be.dto.response.mockexam.MockExamReportResponse;
import com.example.be.dto.response.mockexam.MockExamSubmitResponse;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EExamTag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test cho Pure Mapper {@link MockExamReportMapper}:
 * Xác minh ánh xạ thuần túy từ dữ liệu đã tính toán sang DTO response.
 */
class MockExamReportMapperTest {

    private MockExamReportMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new MockExamReportMapper();
    }

    @Test
    void toSubmitResponse_mapsFieldsCleanly() {
        DiagnosticAttempt attempt = new DiagnosticAttempt();
        attempt.setId(50L);

        DiagnosticTest test = new DiagnosticTest();
        test.setId(10L);

        MockExamSubmitResponse dto = mapper.toSubmitResponse(
                attempt, test, EExamTag.OUTPUT, 410, 370, 780, 160, 200, true
        );

        assertThat(dto.getAttemptId()).isEqualTo(50L);
        assertThat(dto.getTestId()).isEqualTo(10L);
        assertThat(dto.getExamTag()).isEqualTo(EExamTag.OUTPUT);
        assertThat(dto.getListeningScore()).isEqualTo(410);
        assertThat(dto.getReadingScore()).isEqualTo(370);
        assertThat(dto.getTotalToeicScore()).isEqualTo(780);
        assertThat(dto.getTotalCorrect()).isEqualTo(160);
        assertThat(dto.getTotalQuestions()).isEqualTo(200);
        assertThat(dto.getIsAimAchieved()).isTrue();
    }

    @Test
    void toReportResponse_mapsCalculatedComponentsAndDefaultTitle() {
        DiagnosticAttempt attempt = new DiagnosticAttempt();
        attempt.setId(99L);
        attempt.setCompletedAt(LocalDateTime.of(2026, 12, 7, 12, 0));
        attempt.setDurationSeconds(6800);

        DiagnosticTest test = new DiagnosticTest();
        test.setId(2L);

        PartAbilityBreakdownResponse abilityDto = PartAbilityBreakdownResponse.builder()
                .abilityId(5L)
                .abilityName("Từ loại")
                .partNo(5)
                .partName("Part 5")
                .correctCount(8)
                .totalCount(10)
                .accuracyPercent(80)
                .status(EAbilityStatus.STABLE.name())
                .build();
        AbilityRadarResponse radarDto = AbilityRadarResponse.builder()
                .partNo(5)
                .code("PART_5")
                .name("Part 5")
                .score(80)
                .status(EAbilityStatus.STABLE.name())
                .build();
        MockExamPartComparisonItem partDto = mapper.toPartComparisonItem(
                5L, 5, "Part 5", 8, 10, 80, 50, 30, List.of(abilityDto)
        );

        MockExamReportResponse report = mapper.toReportResponse(
                attempt,
                test,
                EExamTag.OUTPUT,
                400,
                350,
                750,
                80,
                100,
                80,
                70,
                100,
                70,
                150,
                200,
                750,
                true,
                true,
                0,
                List.of(radarDto),
                List.of(radarDto),
                List.of(partDto),
                null,
                null,
                "Đạt mục tiêu",
                "Chi tiết"
        );

        assertThat(report.getTestTitle()).isEqualTo("Đề thi thử TOEIC chuẩn ETS");
        assertThat(report.getTotalToeicScore()).isEqualTo(750);
        assertThat(report.getCanViewReview()).isTrue();
        assertThat(report.getPartResults()).hasSize(1);
        assertThat(report.getRemainingWeakAbilities()).isEmpty();
        assertThat(report.getRecommendations()).isEmpty();
        assertThat(radarDto.getCode()).isEqualTo("PART_5");
        assertThat(abilityDto.getStatus()).isEqualTo("STABLE");
    }
}
