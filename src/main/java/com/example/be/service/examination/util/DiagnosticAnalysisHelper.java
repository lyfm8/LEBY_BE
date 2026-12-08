package com.example.be.service.examination.util;

import com.example.be.entity.ability.Ability;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tiện ích phân tích dữ liệu câu trả lời và năng lực dùng chung cho các báo cáo
 * thi chẩn đoán (UC07) và thi thử TOEIC (UC17 - UC18).
 */
public final class DiagnosticAnalysisHelper {

    public static final float DEFAULT_CONFIRM_CUTOFF = 50.0f;
    public static final float DEFAULT_STABLE_CUTOFF = 75.0f;
    private static final float FULL_PERCENT_SCALE = 100.0f;

    private DiagnosticAnalysisHelper() {
    }

    /**
     * Lập chỉ mục danh sách câu trả lời theo {@code questionId} để tra cứu O(1).
     */
    public static Map<Long, DiagnosticAnswer> indexAnswersByQuestionId(List<DiagnosticAnswer> answers) {
        if (answers == null || answers.isEmpty()) {
            return Collections.emptyMap();
        }
        return answers.stream()
                .filter(a -> a != null && a.getQuestion() != null)
                .collect(Collectors.toMap(
                        a -> a.getQuestion().getId(),
                        a -> a,
                        (first, second) -> first
                ));
    }

    /**
     * Lập chỉ mục quy tắc đánh giá năng lực theo {@code abilityId} để tra cứu O(1).
     */
    public static Map<Long, AbilityEvaluationRule> indexRulesByAbilityId(List<AbilityEvaluationRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return Collections.emptyMap();
        }
        return rules.stream()
                .filter(r -> r != null && r.getAbility() != null)
                .collect(Collectors.toMap(
                        r -> r.getAbility().getId(),
                        r -> r,
                        (first, second) -> first
                ));
    }

    /**
     * Kiểm tra câu hỏi có được học viên trả lời đúng trong bản đồ đáp án hay không.
     */
    public static boolean isQuestionCorrect(Question question, Map<Long, DiagnosticAnswer> answerByQuestionId) {
        if (question == null || answerByQuestionId == null) {
            return false;
        }
        DiagnosticAnswer answer = answerByQuestionId.get(question.getId());
        return answer != null && Boolean.TRUE.equals(answer.getIsCorrect());
    }

    /**
     * Gom nhóm thống kê số câu đúng / tổng số câu theo từng {@link Ability} trong danh sách câu hỏi của một Part,
     * giữ nguyên thứ tự xuất hiện ban đầu.
     */
    public static List<AbilityStat> aggregateAbilityStats(
            List<Question> partQuestions,
            Map<Long, DiagnosticAnswer> answerByQuestionId
    ) {
        if (partQuestions == null || partQuestions.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, MutableAbilityBucket> buckets = new LinkedHashMap<>();
        for (Question question : partQuestions) {
            if (question == null || question.getQuestionAbilities() == null) {
                continue;
            }
            boolean correct = isQuestionCorrect(question, answerByQuestionId);
            for (QuestionAbility qa : question.getQuestionAbilities()) {
                Ability ability = qa != null ? qa.getAbility() : null;
                if (ability == null) {
                    continue;
                }
                MutableAbilityBucket bucket = buckets.computeIfAbsent(
                        ability.getId(),
                        ignored -> new MutableAbilityBucket(ability.getId(), ability.getName())
                );
                bucket.total++;
                if (correct) {
                    bucket.correct++;
                }
            }
        }

        List<AbilityStat> stats = new ArrayList<>(buckets.size());
        for (MutableAbilityBucket bucket : buckets.values()) {
            float accuracy = bucket.total > 0 ? (bucket.correct * FULL_PERCENT_SCALE) / bucket.total : 0.0f;
            stats.add(new AbilityStat(bucket.abilityId, bucket.abilityName, bucket.correct, bucket.total, accuracy));
        }
        return stats;
    }

    /**
     * Đánh giá trạng thái năng lực (WEAK / STABLE) dựa trên {@link AbilityEvaluationRule} nếu có,
     * hoặc dự phòng bằng ngưỡng chuẩn 50% (CONFIRM) / 75% (các nhánh còn lại).
     */
    public static EAbilityStatus evaluateAbilityStatus(
            float accuracy,
            EPartDirective directive,
            AbilityEvaluationRule rule
    ) {
        if (rule != null) {
            return rule.isWeak(accuracy, directive) ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
        }
        float cutoff = directive == EPartDirective.CONFIRM ? DEFAULT_CONFIRM_CUTOFF : DEFAULT_STABLE_CUTOFF;
        return accuracy < cutoff ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
    }

    /**
     * Quy đổi chỉ thị phân nhánh của Part sang trạng thái hiển thị trên biểu đồ Radar 7 chiều.
     */
    public static EAbilityStatus mapDirectiveToRadarStatus(EPartDirective directive) {
        if (directive == null) {
            return EAbilityStatus.DEVELOPING;
        }
        return switch (directive) {
            case PASS -> EAbilityStatus.STABLE;
            case CONFIRM -> EAbilityStatus.DEVELOPING;
            case ABILITY_DIAGNOSTIC, FULL_PART -> EAbilityStatus.WEAK;
        };
    }

    /**
     * Kết quả thống kê bất biến cho một kỹ năng con (Ability) trong phạm vi một Part.
     */
    public record AbilityStat(
            Long abilityId,
            String abilityName,
            int correctCount,
            int totalCount,
            float accuracyPercent
    ) {
    }

    private static final class MutableAbilityBucket {
        final Long abilityId;
        final String abilityName;
        int total = 0;
        int correct = 0;

        MutableAbilityBucket(Long abilityId, String abilityName) {
            this.abilityId = abilityId;
            this.abilityName = abilityName;
        }
    }
}
