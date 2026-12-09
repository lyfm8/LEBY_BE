package com.example.be.service.examination.util;

import com.example.be.entity.ability.Ability;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import com.example.be.service.examination.util.DiagnosticAnalysisHelper.AbilityStat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosticAnalysisHelperTest {

    @Test
    void indexAnswersAndRules_handlesNullEmptyAndDuplicates() {
        assertThat(DiagnosticAnalysisHelper.indexAnswersByQuestionId(null)).isEmpty();
        assertThat(DiagnosticAnalysisHelper.indexRulesByAbilityId(List.of())).isEmpty();

        Question q1 = new Question();
        q1.setId(10L);
        DiagnosticAnswer first = new DiagnosticAnswer();
        first.setQuestion(q1);
        first.setIsCorrect(true);
        DiagnosticAnswer dup = new DiagnosticAnswer();
        dup.setQuestion(q1);
        dup.setIsCorrect(false);

        Map<Long, DiagnosticAnswer> answerMap = DiagnosticAnalysisHelper.indexAnswersByQuestionId(List.of(first, dup));
        assertThat(answerMap).containsOnlyKeys(10L);
        assertThat(DiagnosticAnalysisHelper.isQuestionCorrect(q1, answerMap)).isTrue();
        assertThat(DiagnosticAnalysisHelper.isQuestionCorrect(null, answerMap)).isFalse();
    }

    @Test
    void aggregateAbilityStats_countsCorrectAndTotalPreservingOrder() {
        Ability grammar = new Ability();
        grammar.setId(1L);
        grammar.setName("Grammar");

        Ability vocab = new Ability();
        vocab.setId(2L);
        vocab.setName("Vocabulary");

        Question q1 = new Question();
        q1.setId(101L);
        QuestionAbility qa1 = new QuestionAbility();
        qa1.setAbility(grammar);
        q1.setQuestionAbilities(List.of(qa1));

        Question q2 = new Question();
        q2.setId(102L);
        QuestionAbility qa2a = new QuestionAbility();
        qa2a.setAbility(grammar);
        QuestionAbility qa2b = new QuestionAbility();
        qa2b.setAbility(vocab);
        q2.setQuestionAbilities(List.of(qa2a, qa2b));

        DiagnosticAnswer a1 = new DiagnosticAnswer();
        a1.setQuestion(q1);
        a1.setIsCorrect(true);
        DiagnosticAnswer a2 = new DiagnosticAnswer();
        a2.setQuestion(q2);
        a2.setIsCorrect(false);

        Map<Long, DiagnosticAnswer> answerMap = DiagnosticAnalysisHelper.indexAnswersByQuestionId(List.of(a1, a2));
        List<AbilityStat> stats = DiagnosticAnalysisHelper.aggregateAbilityStats(List.of(q1, q2), answerMap);

        assertThat(stats).hasSize(2);
        assertThat(stats.get(0)).isEqualTo(new AbilityStat(1L, "Grammar", 1, 2, 50.0f));
        assertThat(stats.get(1)).isEqualTo(new AbilityStat(2L, "Vocabulary", 0, 1, 0.0f));
    }

    @Test
    void evaluateAbilityStatus_usesRuleOrFallbackThresholds() {
        AbilityEvaluationRule rule = new AbilityEvaluationRule();
        rule.setDevelopingThreshold(60.0f);
        rule.setStableThreshold(80.0f);

        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(55.0f, EPartDirective.CONFIRM, rule))
                .isEqualTo(EAbilityStatus.WEAK);
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(60.0f, EPartDirective.CONFIRM, rule))
                .isEqualTo(EAbilityStatus.STABLE);
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(75.0f, EPartDirective.ABILITY_DIAGNOSTIC, rule))
                .isEqualTo(EAbilityStatus.WEAK);

        // Fallback khi chưa có rule
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(49.0f, EPartDirective.CONFIRM, null))
                .isEqualTo(EAbilityStatus.WEAK);
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(50.0f, EPartDirective.CONFIRM, null))
                .isEqualTo(EAbilityStatus.STABLE);
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(74.0f, EPartDirective.ABILITY_DIAGNOSTIC, null))
                .isEqualTo(EAbilityStatus.WEAK);
        assertThat(DiagnosticAnalysisHelper.evaluateAbilityStatus(75.0f, EPartDirective.ABILITY_DIAGNOSTIC, null))
                .isEqualTo(EAbilityStatus.STABLE);
    }

    @Test
    void mapDirectiveToRadarStatus_mapsAllValuesSafely() {
        assertThat(DiagnosticAnalysisHelper.mapDirectiveToRadarStatus(EPartDirective.PASS))
                .isEqualTo(EAbilityStatus.STABLE);
        assertThat(DiagnosticAnalysisHelper.mapDirectiveToRadarStatus(EPartDirective.CONFIRM))
                .isEqualTo(EAbilityStatus.DEVELOPING);
        assertThat(DiagnosticAnalysisHelper.mapDirectiveToRadarStatus(EPartDirective.ABILITY_DIAGNOSTIC))
                .isEqualTo(EAbilityStatus.WEAK);
        assertThat(DiagnosticAnalysisHelper.mapDirectiveToRadarStatus(EPartDirective.FULL_PART))
                .isEqualTo(EAbilityStatus.WEAK);
        assertThat(DiagnosticAnalysisHelper.mapDirectiveToRadarStatus(null))
                .isEqualTo(EAbilityStatus.DEVELOPING);
    }
}
