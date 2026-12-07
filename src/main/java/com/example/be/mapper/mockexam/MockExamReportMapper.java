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
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Mapper thuần túy chuyển đổi dữ liệu đã được tính toán từ tầng Service
 * sang các DTO kết quả và báo cáo thi thử TOEIC (UC17 & UC18 - BR15).
 * Toàn bộ nghiệp vụ quy đổi điểm, đánh giá ngưỡng và sinh khuyến nghị nằm tại {@code MockExamReportAnalysisService}.
 */
@Component
public class MockExamReportMapper {

    private static final String DEFAULT_MOCK_TEST_TITLE = "Đề thi thử TOEIC chuẩn ETS";

    /**
     * Ánh xạ kết quả tóm tắt ngay sau khi nộp bài thi thử TOEIC 200 câu (UC17).
     */
    public MockExamSubmitResponse toSubmitResponse(
            DiagnosticAttempt attempt,
            DiagnosticTest test,
            EExamTag examTag,
            int listeningScore,
            int readingScore,
            int totalToeicScore,
            int totalCorrect,
            int totalQuestions,
            Boolean isAimAchieved
    ) {
        return MockExamSubmitResponse.builder()
                .attemptId(attempt.getId())
                .testId(test != null ? test.getId() : null)
                .examTag(examTag)
                .listeningScore(listeningScore)
                .readingScore(readingScore)
                .totalToeicScore(totalToeicScore)
                .totalCorrect(totalCorrect)
                .totalQuestions(totalQuestions)
                .isAimAchieved(isAimAchieved)
                .build();
    }

    /**
     * Ánh xạ kết quả đánh giá một kỹ năng con (Ability) sang {@link PartAbilityBreakdownResponse}.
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
     * Ánh xạ dữ liệu một trục Part trên biểu đồ Radar 7 chiều sang {@link AbilityRadarResponse}.
     */
    public AbilityRadarResponse toAbilityRadarResponse(
            int partNo,
            int scorePercent,
            EAbilityStatus status
    ) {
        return AbilityRadarResponse.builder()
                .partNo(partNo)
                .code("PART_" + partNo)
                .name("Part " + partNo)
                .score(scorePercent)
                .status(status != null ? status.name() : null)
                .build();
    }

    /**
     * Ánh xạ thông số kết quả và đối sánh Trước vs Sau của một Part sang {@link MockExamPartComparisonItem}.
     */
    public MockExamPartComparisonItem toPartComparisonItem(
            Long partId,
            int partNo,
            String partName,
            int correctCount,
            int totalQuestions,
            int afterScorePercent,
            Integer beforeScorePercent,
            Integer scoreDelta,
            List<PartAbilityBreakdownResponse> abilities
    ) {
        return MockExamPartComparisonItem.builder()
                .partId(partId)
                .partNo(partNo)
                .name(partName)
                .correctCount(correctCount)
                .totalQuestions(totalQuestions)
                .score(afterScorePercent)
                .beforeScore(beforeScorePercent)
                .scoreDelta(scoreDelta)
                .abilities(abilities != null ? abilities : Collections.emptyList())
                .build();
    }

    /**
     * Đóng gói toàn bộ dữ liệu lượt thi thử và kết quả phân tích thành {@link MockExamReportResponse}.
     */
    public MockExamReportResponse toReportResponse(
            DiagnosticAttempt mockAttempt,
            DiagnosticTest test,
            EExamTag examTag,
            int listeningScore,
            int readingScore,
            int totalToeicScore,
            int listeningCorrect,
            int listeningTotal,
            int listeningPercent,
            int readingCorrect,
            int readingTotal,
            int readingPercent,
            int totalCorrect,
            int totalQuestions,
            Integer targetScore,
            Boolean isAimAchieved,
            boolean canViewReview,
            Integer scoreDifference,
            List<AbilityRadarResponse> beforeRadar,
            List<AbilityRadarResponse> afterRadar,
            List<MockExamPartComparisonItem> partResults,
            List<PartAbilityBreakdownResponse> remainingWeakAbilities,
            List<String> recommendations,
            String summaryHeadline,
            String summaryMessage
    ) {
        return MockExamReportResponse.builder()
                .attemptId(mockAttempt.getId())
                .testId(test != null ? test.getId() : null)
                .testTitle(test != null && test.getTitle() != null ? test.getTitle() : DEFAULT_MOCK_TEST_TITLE)
                .examTag(examTag)
                .completedAt(mockAttempt.getCompletedAt())
                .durationSeconds(mockAttempt.getDurationSeconds())
                .listeningScore(listeningScore)
                .readingScore(readingScore)
                .totalToeicScore(totalToeicScore)
                .listeningCorrect(listeningCorrect)
                .listeningTotal(listeningTotal)
                .listeningPercent(listeningPercent)
                .readingCorrect(readingCorrect)
                .readingTotal(readingTotal)
                .readingPercent(readingPercent)
                .totalCorrect(totalCorrect)
                .totalQuestions(totalQuestions)
                .targetScore(targetScore)
                .isAimAchieved(isAimAchieved)
                .canViewReview(canViewReview)
                .scoreDifference(scoreDifference)
                .beforeRadar(beforeRadar)
                .afterRadar(afterRadar)
                .partResults(partResults != null ? partResults : Collections.emptyList())
                .remainingWeakAbilities(remainingWeakAbilities != null ? remainingWeakAbilities : Collections.emptyList())
                .recommendations(recommendations != null ? recommendations : Collections.emptyList())
                .summaryHeadline(summaryHeadline)
                .summaryMessage(summaryMessage)
                .build();
    }
}
