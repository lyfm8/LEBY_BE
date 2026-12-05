package com.example.be.mapper.diagnostic;

import com.example.be.dto.response.diagnostic.AbilityRadarResponse;
import com.example.be.dto.response.diagnostic.DiagnosticAiRoadmapSummaryResponse;
import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.dto.response.diagnostic.PartAbilityBreakdownResponse;
import com.example.be.dto.response.diagnostic.PartResultDetailResponse;
import com.example.be.dto.response.diagnostic.SectionScoresResponse;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.user.TargetProfile;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Mapper thuần túy chuyển đổi dữ liệu đã tính toán từ tầng Service sang các DTO báo cáo chẩn đoán (UC07).
 * Toàn bộ nghiệp vụ thống kê, tính điểm TOEIC, đánh giá Ability và sinh khuyến nghị nằm ở tầng Service.
 */
@Component
public class DiagnosticResultMapper {

    private static final String DEFAULT_TEST_TITLE = "Bài thi chẩn đoán năng lực";

    /**
     * Ánh xạ thông số hai kỹ năng Listening / Reading sang {@link SectionScoresResponse}.
     */
    public SectionScoresResponse toSectionScoresResponse(
            int listeningScore,
            int readingScore,
            int listeningCorrect,
            int listeningTotal,
            int readingCorrect,
            int readingTotal,
            int listeningPercent,
            int readingPercent
    ) {
        return SectionScoresResponse.builder()
                .listening(listeningScore)
                .reading(readingScore)
                .listeningCorrect(listeningCorrect)
                .listeningTotal(listeningTotal)
                .readingCorrect(readingCorrect)
                .readingTotal(readingTotal)
                .listeningPercent(listeningPercent)
                .readingPercent(readingPercent)
                .build();
    }

    /**
     * Ánh xạ kết quả phân tích một kỹ năng con (Ability) sang {@link PartAbilityBreakdownResponse}.
     */
    public PartAbilityBreakdownResponse toPartAbilityBreakdownResponse(
            Long abilityId,
            String abilityName,
            int partNo,
            String partName,
            int correctCount,
            int totalCount,
            int accuracyPercent,
            EAbilityStatus status
    ) {
        return PartAbilityBreakdownResponse.builder()
                .abilityId(abilityId)
                .abilityName(abilityName)
                .partNo(partNo)
                .partName(partName)
                .correctCount(correctCount)
                .totalCount(totalCount)
                .accuracyPercent(accuracyPercent)
                .status(status != null ? status.name() : null)
                .build();
    }

    /**
     * Ánh xạ kết quả một Part TOEIC kèm nhãn phân nhánh hiển thị sang {@link PartResultDetailResponse}.
     */
    public PartResultDetailResponse toPartResultDetailResponse(
            Long partId,
            int partNo,
            String partName,
            int correctCount,
            int totalQuestions,
            int scorePercent,
            int maxScorePercent,
            EPartDirective directive,
            List<PartAbilityBreakdownResponse> abilities
    ) {
        return PartResultDetailResponse.builder()
                .partId(partId)
                .partNo(partNo)
                .name(partName)
                .correctCount(correctCount)
                .totalQuestions(totalQuestions)
                .score(scorePercent)
                .maxScore(maxScorePercent)
                .directive(directive != null ? directive.name() : null)
                .directiveLabel(resolveDirectiveLabel(directive))
                .abilities(abilities != null ? abilities : Collections.emptyList())
                .build();
    }

    /**
     * Ánh xạ dữ liệu một trục trên biểu đồ Radar 7 chiều sang {@link AbilityRadarResponse}.
     */
    public AbilityRadarResponse toAbilityRadarResponse(
            int partNo,
            int scorePercent,
            EPartDirective directive
    ) {
        return AbilityRadarResponse.builder()
                .partNo(partNo)
                .code("PART_" + partNo)
                .name("Part " + partNo)
                .score(scorePercent)
                .status(mapDirectiveToRadarStatus(directive).name())
                .build();
    }

    /**
     * Ánh xạ nội dung khuyến nghị lộ trình học sang {@link DiagnosticAiRoadmapSummaryResponse}.
     */
    public DiagnosticAiRoadmapSummaryResponse toRoadmapSummaryResponse(
            String radarInsight,
            List<Integer> focusParts,
            int moduleCount,
            String recommendedAction,
            String secondaryAction
    ) {
        return DiagnosticAiRoadmapSummaryResponse.builder()
                .radarInsight(radarInsight)
                .focusParts(focusParts != null ? focusParts : Collections.emptyList())
                .moduleCount(moduleCount)
                .recommendedAction(recommendedAction)
                .secondaryAction(secondaryAction)
                .build();
    }

    /**
     * Đóng gói toàn bộ dữ liệu lượt thi và các thành phần đã ánh xạ thành {@link DiagnosticResultDetailResponse}.
     */
    public DiagnosticResultDetailResponse toDetailResponse(
            DiagnosticAttempt attempt,
            TargetProfile targetProfile,
            LearningPath learningPath,
            int predictedScore,
            int totalQuestions,
            int totalCorrect,
            SectionScoresResponse sectionScores,
            List<PartResultDetailResponse> partResults,
            List<AbilityRadarResponse> abilitiesRadar,
            List<PartAbilityBreakdownResponse> weakAbilities,
            List<PartAbilityBreakdownResponse> exemptedAbilities,
            List<String> passedParts,
            DiagnosticAiRoadmapSummaryResponse roadmapSummary,
            boolean hasViewedReview,
            boolean canRetakeDiagnostic
    ) {
        if (attempt == null) {
            return null;
        }
        return DiagnosticResultDetailResponse.builder()
                .attemptId(attempt.getId())
                .testTitle(attempt.getDiagnosticTest() != null
                        ? attempt.getDiagnosticTest().getTitle()
                        : DEFAULT_TEST_TITLE)
                .completedAt(attempt.getCompletedAt())
                .learningPathId(learningPath != null ? learningPath.getId() : null)
                .predictedScore(predictedScore)
                .targetScore(targetProfile != null ? targetProfile.getTargetTotalScore() : null)
                .totalQuestions(totalQuestions)
                .correctAnswers(totalCorrect)
                .durationSeconds(attempt.getDurationSeconds())
                .sectionScores(sectionScores)
                .partResults(partResults != null ? partResults : Collections.emptyList())
                .abilitiesRadar(abilitiesRadar != null ? abilitiesRadar : Collections.emptyList())
                .weakAbilities(weakAbilities != null ? weakAbilities : Collections.emptyList())
                .exemptedAbilities(exemptedAbilities != null ? exemptedAbilities : Collections.emptyList())
                .passedParts(passedParts != null ? passedParts : Collections.emptyList())
                .aiRoadmapSummary(roadmapSummary)
                .hasViewedReview(hasViewedReview)
                .canRetakeDiagnostic(canRetakeDiagnostic)
                .build();
    }

    private EAbilityStatus mapDirectiveToRadarStatus(EPartDirective directive) {
        if (directive == null) {
            return EAbilityStatus.DEVELOPING;
        }
        return switch (directive) {
            case PASS -> EAbilityStatus.STABLE;
            case CONFIRM -> EAbilityStatus.DEVELOPING;
            case ABILITY_DIAGNOSTIC, FULL_PART -> EAbilityStatus.WEAK;
        };
    }

    private String resolveDirectiveLabel(EPartDirective directive) {
        if (directive == null) {
            return "Cần đánh giá";
        }
        return switch (directive) {
            case PASS -> "Đạt chuẩn";
            case CONFIRM -> "Cận chuẩn";
            case ABILITY_DIAGNOSTIC -> "Dưới chuẩn";
            case FULL_PART -> "Mất gốc";
        };
    }
}
