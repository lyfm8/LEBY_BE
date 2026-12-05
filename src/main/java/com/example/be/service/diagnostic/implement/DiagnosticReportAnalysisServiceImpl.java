package com.example.be.service.diagnostic.implement;

import com.example.be.dto.response.diagnostic.AbilityRadarResponse;
import com.example.be.dto.response.diagnostic.DiagnosticAiRoadmapSummaryResponse;
import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.dto.response.diagnostic.PartAbilityBreakdownResponse;
import com.example.be.dto.response.diagnostic.PartResultDetailResponse;
import com.example.be.dto.response.diagnostic.SectionScoresResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.ability.UserAbility;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.content.Part;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.setting.ToeicScoreConversion;
import com.example.be.entity.user.TargetProfile;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import com.example.be.mapper.diagnostic.DiagnosticResultMapper;
import com.example.be.service.diagnostic.service.DiagnosticReportAnalysisService;
import com.example.be.service.exam.util.ToeicScoreCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ phân tích báo cáo chẩn đoán năng lực TOEIC (UC07):
 * - Thống kê câu đúng/tổng theo Section (Listening/Reading), 7 Part và từng Ability.
 * - Quy đổi điểm Listening (5 - 495), Reading (5 - 495) và tổng điểm TOEIC (10 - 990) qua {@link ToeicScoreCalculator}.
 * - Đánh giá trạng thái từng Ability, sinh khuyến nghị lộ trình và ủy quyền dựng DTO cho {@link DiagnosticResultMapper}.
 */
@Service
@RequiredArgsConstructor
public class DiagnosticReportAnalysisServiceImpl implements DiagnosticReportAnalysisService {

    private static final int MAX_PART_SCORE_PERCENT = 100;
    private static final int LISTENING_PART_MAX = 4;
    private static final int TOTAL_TOEIC_PARTS = 7;
    private static final float DEFAULT_CONFIRM_CUTOFF = 50.0f;
    private static final float DEFAULT_STABLE_CUTOFF = 75.0f;
    private static final Pattern PART_NUMBER_PATTERN = Pattern.compile("Part\\s*(\\d+)", Pattern.CASE_INSENSITIVE);

    private final ToeicScoreCalculator toeicScoreCalculator;
    private final DiagnosticResultMapper diagnosticResultMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public DiagnosticResultDetailResponse buildDetailReport(
            DiagnosticAttempt attempt,
            List<PartDiagnosticResult> partResults,
            List<DiagnosticAnswer> answers,
            List<Question> examQuestions,
            List<UserAbility> userAbilities,
            List<AbilityEvaluationRule> abilityRules,
            TargetProfile targetProfile,
            LearningPath learningPath,
            Map<Integer, ToeicScoreConversion> conversionMap,
            boolean hasAnyReviewedAttempt
    ) {
        // Bước 1: Lập chỉ mục câu trả lời, UserAbility và AbilityEvaluationRule để tra cứu O(1)
        Map<Long, DiagnosticAnswer> answerByQuestionId = indexAnswersByQuestionId(answers);
        Map<Long, UserAbility> userAbilityByAbilityId = indexUserAbilitiesByAbilityId(userAbilities);
        Map<Long, AbilityEvaluationRule> ruleByAbilityId = indexRulesByAbilityId(abilityRules);

        // Bước 2: Nhóm câu hỏi của đề theo Part để thống kê chính xác cho từng Part và 2 kỹ năng Nghe/Đọc
        List<Question> safeQuestions = examQuestions != null ? examQuestions : Collections.emptyList();
        Map<Long, List<Question>> questionsByPartId = groupQuestionsByPartId(safeQuestions);

        int totalQuestions = !safeQuestions.isEmpty() ? safeQuestions.size() : answerByQuestionId.size();
        int totalCorrect = !safeQuestions.isEmpty()
                ? (int) safeQuestions.stream().filter(q -> isQuestionCorrect(q, answerByQuestionId)).count()
                : (int) answerByQuestionId.values().stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();

        // Bước 3: Tính điểm 2 kỹ năng Listening/Reading (5 - 495) qua bảng quy đổi ETS và cộng trực tiếp thành tổng TOEIC (10 - 990)
        SectionScoresResponse sectionScores = buildSectionScores(safeQuestions, answerByQuestionId, conversionMap);
        int predictedScore = toeicScoreCalculator.calculateTotalScore(
                sectionScores.getListening(),
                sectionScores.getReading()
        );

        // Bước 4: Phân tích chi tiết 7 Part, biểu đồ Radar 7 chiều, Ability cần bồi dưỡng và Part miễn học
        List<PartDiagnosticResult> sortedPartResults = new ArrayList<>(
                partResults != null ? partResults : Collections.emptyList()
        );
        sortedPartResults.sort(Comparator.comparingInt(pr -> resolvePartNumber(pr.getPart())));

        List<PartResultDetailResponse> partDetailResponses = new ArrayList<>();
        List<AbilityRadarResponse> radarResponses = new ArrayList<>();
        List<PartAbilityBreakdownResponse> weakAbilities = new ArrayList<>();
        List<PartAbilityBreakdownResponse> exemptedAbilities = new ArrayList<>();
        List<String> passedParts = new ArrayList<>();
        List<Integer> focusParts = new ArrayList<>();

        for (PartDiagnosticResult pr : sortedPartResults) {
            Part part = pr.getPart();
            int partNo = resolvePartNumber(part);
            String partName = part != null && part.getName() != null ? part.getName() : "Part " + partNo;
            Long partId = part != null ? part.getId() : (long) partNo;

            List<Question> partQuestions = questionsByPartId.getOrDefault(partId, Collections.emptyList());
            int partTotal = partQuestions.size();
            int partCorrect = (int) partQuestions.stream()
                    .filter(q -> isQuestionCorrect(q, answerByQuestionId))
                    .count();
            int scorePercent = Math.round(pr.getScore() != null
                    ? pr.getScore()
                    : (partTotal > 0 ? (partCorrect * 100.0f) / partTotal : 0.0f));
            scorePercent = Math.max(0, Math.min(MAX_PART_SCORE_PERCENT, scorePercent));

            List<PartAbilityBreakdownResponse> partAbilities = buildPartAbilityBreakdowns(
                    partNo,
                    partName,
                    partQuestions,
                    answerByQuestionId,
                    pr.getDirective(),
                    userAbilityByAbilityId,
                    ruleByAbilityId
            );

            partDetailResponses.add(diagnosticResultMapper.toPartResultDetailResponse(
                    partId,
                    partNo,
                    partName,
                    partCorrect,
                    partTotal,
                    scorePercent,
                    MAX_PART_SCORE_PERCENT,
                    pr.getDirective(),
                    partAbilities
            ));

            radarResponses.add(diagnosticResultMapper.toAbilityRadarResponse(
                    partNo,
                    scorePercent,
                    pr.getDirective()
            ));

            if (pr.getDirective() == EPartDirective.PASS) {
                passedParts.add(partName);
            } else {
                focusParts.add(partNo);
            }

            for (PartAbilityBreakdownResponse ab : partAbilities) {
                if (EAbilityStatus.STABLE.name().equals(ab.getStatus())) {
                    exemptedAbilities.add(ab);
                } else {
                    weakAbilities.add(ab);
                }
            }
        }

        // Bước 5: Tổng hợp thông điệp khuyến nghị sư phạm và đóng gói DTO cuối qua DiagnosticResultMapper
        Integer targetScore = targetProfile != null ? targetProfile.getTargetTotalScore() : null;
        boolean hasGeneratedRoadmap = learningPath != null;
        int moduleCount = hasGeneratedRoadmap && learningPath.getItems() != null
                ? learningPath.getItems().size()
                : 0;

        DiagnosticAiRoadmapSummaryResponse roadmapSummary = buildRoadmapSummary(
                predictedScore,
                targetScore,
                sectionScores,
                focusParts,
                passedParts,
                moduleCount,
                hasGeneratedRoadmap
        );

        boolean hasViewedThisAttempt = (attempt != null && Boolean.TRUE.equals(attempt.getHasViewedReview()))
                || hasAnyReviewedAttempt;

        return diagnosticResultMapper.toDetailResponse(
                attempt,
                targetProfile,
                learningPath,
                predictedScore,
                totalQuestions,
                totalCorrect,
                sectionScores,
                partDetailResponses,
                radarResponses,
                weakAbilities,
                exemptedAbilities,
                passedParts,
                roadmapSummary,
                hasViewedThisAttempt,
                !hasAnyReviewedAttempt
        );
    }

    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    private Map<Long, DiagnosticAnswer> indexAnswersByQuestionId(List<DiagnosticAnswer> answers) {
        if (answers == null || answers.isEmpty()) {
            return Collections.emptyMap();
        }
        return answers.stream()
                .filter(a -> a.getQuestion() != null)
                .collect(Collectors.toMap(
                        a -> a.getQuestion().getId(),
                        a -> a,
                        (first, second) -> first
                ));
    }

    private Map<Long, UserAbility> indexUserAbilitiesByAbilityId(List<UserAbility> userAbilities) {
        if (userAbilities == null || userAbilities.isEmpty()) {
            return Collections.emptyMap();
        }
        return userAbilities.stream()
                .filter(ua -> ua.getAbility() != null)
                .collect(Collectors.toMap(
                        ua -> ua.getAbility().getId(),
                        ua -> ua,
                        (first, second) -> first
                ));
    }

    private Map<Long, AbilityEvaluationRule> indexRulesByAbilityId(List<AbilityEvaluationRule> abilityRules) {
        if (abilityRules == null || abilityRules.isEmpty()) {
            return Collections.emptyMap();
        }
        return abilityRules.stream()
                .filter(r -> r.getAbility() != null)
                .collect(Collectors.toMap(
                        r -> r.getAbility().getId(),
                        r -> r,
                        (first, second) -> first
                ));
    }

    private Map<Long, List<Question>> groupQuestionsByPartId(List<Question> questions) {
        Map<Long, List<Question>> grouped = new LinkedHashMap<>();
        for (Question q : questions) {
            if (q != null && q.getPart() != null) {
                grouped.computeIfAbsent(q.getPart().getId(), k -> new ArrayList<>()).add(q);
            }
        }
        return grouped;
    }

    private SectionScoresResponse buildSectionScores(
            List<Question> examQuestions,
            Map<Long, DiagnosticAnswer> answerByQuestionId,
            Map<Integer, ToeicScoreConversion> conversionMap
    ) {
        int listeningTotal = 0;
        int listeningCorrect = 0;
        int readingTotal = 0;
        int readingCorrect = 0;

        for (Question q : examQuestions) {
            if (q == null) {
                continue;
            }
            int partNo = resolvePartNumber(q.getPart());
            boolean isListening = partNo >= 1 && partNo <= LISTENING_PART_MAX;
            boolean correct = isQuestionCorrect(q, answerByQuestionId);

            if (isListening) {
                listeningTotal++;
                if (correct) {
                    listeningCorrect++;
                }
            } else {
                readingTotal++;
                if (correct) {
                    readingCorrect++;
                }
            }
        }

        int listeningPercent = listeningTotal > 0 ? Math.round((listeningCorrect * 100.0f) / listeningTotal) : 0;
        int readingPercent = readingTotal > 0 ? Math.round((readingCorrect * 100.0f) / readingTotal) : 0;
        int listeningScore = toeicScoreCalculator.resolveSectionScore(
                listeningCorrect, listeningTotal, true, conversionMap
        );
        int readingScore = toeicScoreCalculator.resolveSectionScore(
                readingCorrect, readingTotal, false, conversionMap
        );

        return diagnosticResultMapper.toSectionScoresResponse(
                listeningScore,
                readingScore,
                listeningCorrect,
                listeningTotal,
                readingCorrect,
                readingTotal,
                listeningPercent,
                readingPercent
        );
    }

    private List<PartAbilityBreakdownResponse> buildPartAbilityBreakdowns(
            int partNo,
            String partName,
            List<Question> partQuestions,
            Map<Long, DiagnosticAnswer> answerByQuestionId,
            EPartDirective partDirective,
            Map<Long, UserAbility> userAbilityByAbilityId,
            Map<Long, AbilityEvaluationRule> ruleByAbilityId
    ) {
        Map<Long, AbilityBucket> buckets = new LinkedHashMap<>();

        for (Question q : partQuestions) {
            if (q.getQuestionAbilities() == null) {
                continue;
            }
            boolean correct = isQuestionCorrect(q, answerByQuestionId);
            for (QuestionAbility qa : q.getQuestionAbilities()) {
                Ability ability = qa.getAbility();
                if (ability == null) {
                    continue;
                }
                AbilityBucket bucket = buckets.computeIfAbsent(
                        ability.getId(),
                        k -> new AbilityBucket(ability.getId(), ability.getName())
                );
                bucket.total++;
                if (correct) {
                    bucket.correct++;
                }
            }
        }

        List<PartAbilityBreakdownResponse> breakdowns = new ArrayList<>();
        for (AbilityBucket bucket : buckets.values()) {
            float accuracy = bucket.total > 0 ? (bucket.correct * 100.0f) / bucket.total : 0.0f;
            EAbilityStatus status = resolveAbilityStatus(
                    bucket.abilityId,
                    accuracy,
                    partDirective,
                    userAbilityByAbilityId,
                    ruleByAbilityId
            );

            breakdowns.add(diagnosticResultMapper.toPartAbilityBreakdownResponse(
                    bucket.abilityId,
                    bucket.abilityName,
                    partNo,
                    partName,
                    bucket.correct,
                    bucket.total,
                    Math.round(accuracy),
                    status
            ));
        }

        return breakdowns;
    }

    private EAbilityStatus resolveAbilityStatus(
            Long abilityId,
            float accuracy,
            EPartDirective partDirective,
            Map<Long, UserAbility> userAbilityByAbilityId,
            Map<Long, AbilityEvaluationRule> ruleByAbilityId
    ) {
        // Nhánh PASS miễn học toàn bộ Part -> mọi Ability con đều STABLE (được miễn học)
        if (partDirective == EPartDirective.PASS) {
            return EAbilityStatus.STABLE;
        }
        // Nhánh FULL_PART phải học toàn bộ Part -> mọi Ability con đều cần học (không miễn)
        if (partDirective == EPartDirective.FULL_PART) {
            return EAbilityStatus.WEAK;
        }
        UserAbility persisted = userAbilityByAbilityId.get(abilityId);
        if (persisted != null && persisted.getStatus() != null) {
            return persisted.getStatus();
        }
        AbilityEvaluationRule rule = ruleByAbilityId.get(abilityId);
        if (rule != null) {
            return rule.isWeak(accuracy, partDirective) ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
        }
        float cutoff = partDirective == EPartDirective.CONFIRM ? DEFAULT_CONFIRM_CUTOFF : DEFAULT_STABLE_CUTOFF;
        return accuracy < cutoff ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
    }

    private DiagnosticAiRoadmapSummaryResponse buildRoadmapSummary(
            int predictedScore,
            Integer targetScore,
            SectionScoresResponse sectionScores,
            List<Integer> focusParts,
            List<String> passedParts,
            int moduleCount,
            boolean hasGeneratedRoadmap
    ) {
        int listeningPercent = sectionScores.getListeningPercent();
        int readingPercent = sectionScores.getReadingPercent();

        // Tách rõ 4 trường hợp so sánh Nghe và Đọc để tránh lỗi logic khi 2 kỹ năng bằng nhau (VD: cùng 0%)
        String balanceNote;
        if (listeningPercent == 0 && readingPercent == 0) {
            balanceNote = "Cả kỹ năng Nghe và Đọc hiện đều ở mức khởi đầu (0%), bạn cần củng cố lại nền tảng toàn diện.";
        } else if (listeningPercent == readingPercent) {
            balanceNote = String.format("Kỹ năng Nghe và Đọc hiện đang cân bằng ở mức %d%%.", listeningPercent);
        } else if (listeningPercent > readingPercent) {
            balanceNote = String.format("Kỹ năng Nghe (%d%%) đang nhỉnh hơn Đọc (%d%%).", listeningPercent, readingPercent);
        } else {
            balanceNote = String.format("Kỹ năng Đọc (%d%%) đang nhỉnh hơn Nghe (%d%%).", readingPercent, listeningPercent);
        }

        String aimNote = targetScore != null
                ? String.format(" So với mục tiêu AIM %d (hiện ước tính %d điểm), ", targetScore, predictedScore)
                : String.format(" Với điểm ước tính hiện tại %d điểm, ", predictedScore);

        String actionNote;
        if (focusParts.isEmpty()) {
            actionNote = "bạn đã đạt chuẩn toàn bộ 7 Part! Hãy tiếp tục duy trì phong độ bằng các bài luyện tập tổng hợp.";
        } else {
            // Rút gọn gọn gàng khi cần ôn cả 7 phần thay vì liệt kê dài Part 1, Part 2, ..., Part 7
            String focusText = focusParts.size() == TOTAL_TOEIC_PARTS
                    ? "toàn bộ 7 phần thi (Part 1 – Part 7)"
                    : focusParts.stream().map(p -> "Part " + p).collect(Collectors.joining(", "));
            String moduleSuffix = hasGeneratedRoadmap ? String.format(" (%d mô-đun trọng tâm)", moduleCount) : "";
            String passedSuffix = passedParts.isEmpty() ? "" : " và được miễn học " + passedParts.size() + " phần đã đạt chuẩn";
            actionNote = String.format("bạn cần tập trung cải thiện %s%s%s.", focusText, moduleSuffix, passedSuffix);
        }

        return diagnosticResultMapper.toRoadmapSummaryResponse(
                balanceNote + aimNote + actionNote,
                focusParts,
                moduleCount,
                hasGeneratedRoadmap ? "Xem lộ trình học cá nhân của tôi" : "Quay về trang tổng quan",
                "Tải báo cáo tóm tắt"
        );
    }

    private boolean isQuestionCorrect(Question q, Map<Long, DiagnosticAnswer> answerByQuestionId) {
        if (q == null) {
            return false;
        }
        DiagnosticAnswer ans = answerByQuestionId.get(q.getId());
        return ans != null && Boolean.TRUE.equals(ans.getIsCorrect());
    }

    private int resolvePartNumber(Part part) {
        if (part == null) {
            return 1;
        }
        if (part.getName() != null) {
            Matcher matcher = PART_NUMBER_PATTERN.matcher(part.getName());
            if (matcher.find()) {
                try {
                    return Integer.parseInt(matcher.group(1));
                } catch (NumberFormatException ignored) {
                    // Fallback về ID bên dưới
                }
            }
        }
        return part.getId() != null ? part.getId().intValue() : 1;
    }

    private static class AbilityBucket {
        final Long abilityId;
        final String abilityName;
        int total = 0;
        int correct = 0;

        AbilityBucket(Long abilityId, String abilityName) {
            this.abilityId = abilityId;
            this.abilityName = abilityName;
        }
    }
}
