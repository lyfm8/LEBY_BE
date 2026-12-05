package com.example.be.mapper.diagnostic;

import com.example.be.dto.response.diagnostic.AbilityRadarResponse;
import com.example.be.dto.response.diagnostic.DiagnosticAiRoadmapSummaryResponse;
import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.dto.response.diagnostic.PartAbilityBreakdownResponse;
import com.example.be.dto.response.diagnostic.PartResultDetailResponse;
import com.example.be.dto.response.diagnostic.SectionScoresResponse;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.user.TargetProfile;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test cho {@link DiagnosticResultMapper} (Pure Mapper dựng các DTO báo cáo chẩn đoán UC07).
 */
class DiagnosticResultMapperTest {

    private final DiagnosticResultMapper mapper = new DiagnosticResultMapper();

    @Test
    void mappingHelpersAndDetailResponse_mapAllFieldsAndDirectiveLabels() {
        DiagnosticTest test = new DiagnosticTest();
        test.setId(1L);
        test.setTitle("Bài thi chẩn đoán đầu vào");

        DiagnosticAttempt attempt = new DiagnosticAttempt();
        attempt.setId(500L);
        attempt.setDiagnosticTest(test);
        attempt.setCompletedAt(LocalDateTime.of(2026, 12, 5, 10, 0));
        attempt.setDurationSeconds(1200);

        TargetProfile target = new TargetProfile();
        target.setId(3L);
        target.setTargetTotalScore(650);

        LearningPath learningPath = new LearningPath();
        learningPath.setId(88L);

        SectionScoresResponse sectionScores = mapper.toSectionScoresResponse(495, 5, 1, 1, 0, 1, 100, 0);
        PartAbilityBreakdownResponse exemptedAb = mapper.toPartAbilityBreakdownResponse(
                10L, "Nghe tranh có người", 1, "Part 1: Photographs", 1, 1, 100, EAbilityStatus.STABLE
        );
        PartAbilityBreakdownResponse weakAb = mapper.toPartAbilityBreakdownResponse(
                50L, "Ngữ pháp từ loại", 5, "Part 5: Incomplete Sentences", 0, 1, 0, EAbilityStatus.WEAK
        );

        PartResultDetailResponse part1 = mapper.toPartResultDetailResponse(
                1L, 1, "Part 1: Photographs", 1, 1, 100, 100, EPartDirective.PASS, List.of(exemptedAb)
        );
        PartResultDetailResponse part5 = mapper.toPartResultDetailResponse(
                5L, 5, "Part 5: Incomplete Sentences", 0, 1, 0, 100, EPartDirective.FULL_PART, List.of(weakAb)
        );

        AbilityRadarResponse radar1 = mapper.toAbilityRadarResponse(1, 100, EPartDirective.PASS);
        AbilityRadarResponse radar5 = mapper.toAbilityRadarResponse(5, 0, EPartDirective.FULL_PART);

        DiagnosticAiRoadmapSummaryResponse summary = mapper.toRoadmapSummaryResponse(
                "Kỹ năng Nghe (100%) đang nhỉnh hơn Đọc (0%).",
                List.of(5),
                2,
                "Xem lộ trình học cá nhân của tôi",
                "Tải báo cáo tóm tắt"
        );

        DiagnosticResultDetailResponse detail = mapper.toDetailResponse(
                attempt,
                target,
                learningPath,
                500,
                2,
                1,
                sectionScores,
                List.of(part1, part5),
                List.of(radar1, radar5),
                List.of(weakAb),
                List.of(exemptedAb),
                List.of("Part 1: Photographs"),
                summary,
                false,
                true
        );

        assertThat(detail).isNotNull();
        assertThat(detail.getAttemptId()).isEqualTo(500L);
        assertThat(detail.getTestTitle()).isEqualTo("Bài thi chẩn đoán đầu vào");
        assertThat(detail.getLearningPathId()).isEqualTo(88L);
        assertThat(detail.getPredictedScore()).isEqualTo(500);
        assertThat(detail.getTargetScore()).isEqualTo(650);
        assertThat(detail.getSectionScores().getListening()).isEqualTo(495);
        assertThat(detail.getSectionScores().getReading()).isEqualTo(5);

        assertThat(detail.getPartResults().get(0).getDirectiveLabel()).isEqualTo("Đạt chuẩn");
        assertThat(detail.getPartResults().get(1).getDirectiveLabel()).isEqualTo("Mất gốc");
        assertThat(detail.getAbilitiesRadar().get(0).getStatus()).isEqualTo(EAbilityStatus.STABLE.name());
        assertThat(detail.getAbilitiesRadar().get(1).getStatus()).isEqualTo(EAbilityStatus.WEAK.name());
        assertThat(detail.getHasViewedReview()).isFalse();
        assertThat(detail.getCanRetakeDiagnostic()).isTrue();
    }

    @Test
    void toDetailResponse_whenAttemptNull_returnsNull() {
        assertThat(mapper.toDetailResponse(
                null, null, null, 10, 0, 0, null, null, null, null, null, null, null, false, true
        )).isNull();
    }
}
