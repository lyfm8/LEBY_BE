package com.example.be.service.examination.implement;

import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.dto.response.diagnostic.PartAbilityBreakdownResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.ability.UserAbility;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.content.LearningPathItem;
import com.example.be.entity.content.Part;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.ToeicScoreConversion;
import com.example.be.entity.user.TargetProfile;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import com.example.be.mapper.diagnostic.DiagnosticResultMapper;
import com.example.be.service.examination.util.ToeicScoreCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test cho {@link DiagnosticReportAnalysisServiceImpl}:
 * kiểm chứng thống kê 7 Part, quy đổi điểm TOEIC (10 - 990), phân loại Ability và khuyến nghị lộ trình.
 */
class DiagnosticReportAnalysisServiceImplTest {

    private final DiagnosticReportAnalysisServiceImpl analysisService =
            new DiagnosticReportAnalysisServiceImpl(new ToeicScoreCalculator(), new DiagnosticResultMapper());

    @Test
    void buildDetailReport_buildsPartBreakdownScoresAndAbilitiesConsistently() {
        Part part1 = createPart(1L, "Part 1: Photographs");
        Part part5 = createPart(5L, "Part 5: Incomplete Sentences");

        Ability ab1 = createAbility(10L, "Nghe tranh có người");
        Ability ab5 = createAbility(50L, "Ngữ pháp từ loại");

        Question q1 = createQuestion(1L, part1, ab1);
        Question q2 = createQuestion(2L, part5, ab5);

        DiagnosticAnswer a1 = createAnswer(q1, true);
        DiagnosticAnswer a2 = createAnswer(q2, false);

        PartDiagnosticResult pr1 = createPartResult(part1, 100.0f, EPartDirective.PASS);
        PartDiagnosticResult pr5 = createPartResult(part5, 0.0f, EPartDirective.FULL_PART);

        UserAbility ua5 = new UserAbility();
        ua5.setAbility(ab5);
        ua5.setPart(part5);
        ua5.setStatus(EAbilityStatus.WEAK);

        TargetProfile target = new TargetProfile();
        target.setId(3L);
        target.setTargetTotalScore(650);

        LearningPath lp = new LearningPath();
        lp.setId(88L);
        lp.setItems(List.of(new LearningPathItem(), new LearningPathItem()));

        DiagnosticAttempt attempt = createAttempt(500L);

        DiagnosticResultDetailResponse detail = analysisService.buildDetailReport(
                attempt,
                List.of(pr5, pr1),
                List.of(a1, a2),
                List.of(q1, q2),
                List.of(ua5),
                List.of(),
                target,
                lp,
                Collections.emptyMap(),
                false
        );

        assertThat(detail.getAttemptId()).isEqualTo(500L);
        assertThat(detail.getLearningPathId()).isEqualTo(88L);
        assertThat(detail.getTotalQuestions()).isEqualTo(2);
        assertThat(detail.getCorrectAnswers()).isEqualTo(1);
        // Listening 1/1 = 495, Reading 0/1 = 5 -> Tổng TOEIC = 500
        assertThat(detail.getSectionScores().getListening()).isEqualTo(495);
        assertThat(detail.getSectionScores().getReading()).isEqualTo(5);
        assertThat(detail.getPredictedScore()).isEqualTo(500);
        assertThat(detail.getSectionScores().getListeningPercent()).isEqualTo(100);
        assertThat(detail.getSectionScores().getReadingPercent()).isEqualTo(0);

        assertThat(detail.getPartResults()).hasSize(2);
        assertThat(detail.getPartResults().get(0).getPartNo()).isEqualTo(1);
        assertThat(detail.getPartResults().get(0).getDirectiveLabel()).isEqualTo("Đạt chuẩn");
        assertThat(detail.getPartResults().get(1).getPartNo()).isEqualTo(5);
        assertThat(detail.getPartResults().get(1).getDirectiveLabel()).isEqualTo("Mất gốc");
        assertThat(detail.getPassedParts()).containsExactly("Part 1: Photographs");
        assertThat(detail.getWeakAbilities()).extracting(PartAbilityBreakdownResponse::getAbilityName)
                .containsExactly("Ngữ pháp từ loại");
        assertThat(detail.getExemptedAbilities()).extracting(PartAbilityBreakdownResponse::getAbilityName)
                .containsExactly("Nghe tranh có người");
        assertThat(detail.getAiRoadmapSummary().getFocusParts()).containsExactly(5);
        assertThat(detail.getCanRetakeDiagnostic()).isTrue();

        DiagnosticResultDetailResponse withoutRoadmap = analysisService.buildDetailReport(
                attempt,
                List.of(pr5, pr1),
                List.of(a1, a2),
                List.of(q1, q2),
                List.of(ua5),
                List.of(),
                target,
                null,
                Collections.emptyMap(),
                true
        );
        assertThat(withoutRoadmap.getLearningPathId()).isNull();
        assertThat(withoutRoadmap.getAiRoadmapSummary().getRadarInsight()).doesNotContain("0 mô-đun trọng tâm");
        assertThat(withoutRoadmap.getHasViewedReview()).isTrue();
        assertThat(withoutRoadmap.getCanRetakeDiagnostic()).isFalse();
    }

    @Test
    void buildDetailReport_whenAllWrong_returnsMinimumToeicScore10AndStarterInsight() {
        Part part1 = createPart(1L, "Part 1: Photographs");
        Part part5 = createPart(5L, "Part 5: Incomplete Sentences");
        Ability ab1 = createAbility(10L, "Nghe tranh");
        Ability ab5 = createAbility(50L, "Ngữ pháp");

        Question q1 = createQuestion(1L, part1, ab1);
        Question q2 = createQuestion(2L, part5, ab5);

        DiagnosticAnswer a1 = createAnswer(q1, false);
        DiagnosticAnswer a2 = createAnswer(q2, false);

        PartDiagnosticResult pr1 = createPartResult(part1, 0.0f, EPartDirective.FULL_PART);
        PartDiagnosticResult pr5 = createPartResult(part5, 0.0f, EPartDirective.FULL_PART);

        TargetProfile target = new TargetProfile();
        target.setId(3L);
        target.setTargetTotalScore(650);

        DiagnosticResultDetailResponse detail = analysisService.buildDetailReport(
                createAttempt(501L),
                List.of(pr1, pr5),
                List.of(a1, a2),
                List.of(q1, q2),
                List.of(),
                List.of(),
                target,
                null,
                Collections.emptyMap(),
                false
        );

        assertThat(detail.getSectionScores().getListening()).isEqualTo(5);
        assertThat(detail.getSectionScores().getReading()).isEqualTo(5);
        assertThat(detail.getPredictedScore()).isEqualTo(10);
        assertThat(detail.getAiRoadmapSummary().getRadarInsight()).doesNotContain("nhỉnh hơn");
        assertThat(detail.getAiRoadmapSummary().getRadarInsight()).contains("mức khởi đầu (0%)");
        assertThat(detail.getExemptedAbilities()).isEmpty();
        assertThat(detail.getWeakAbilities()).hasSize(2);
    }

    @Test
    void buildDetailReport_includesStableAbilitiesFromConfirmPartInExemptedAndExcludesFullPart() {
        Part part2 = createPart(2L, "Part 2: Question - Response");
        Part part3 = createPart(3L, "Part 3: Short Conversations");

        Ability abStrong = createAbility(21L, "Wh-Questions Reflex");
        Ability abWeak = createAbility(22L, "Indirect Responses");
        Ability abFullPart = createAbility(31L, "Specific Details");

        Question q1 = createQuestion(101L, part2, abStrong);
        Question q2 = createQuestion(102L, part2, abWeak);
        Question q3 = createQuestion(103L, part3, abFullPart);

        DiagnosticAnswer a1 = createAnswer(q1, true);
        DiagnosticAnswer a2 = createAnswer(q2, false);
        DiagnosticAnswer a3 = createAnswer(q3, true);

        PartDiagnosticResult pr2 = createPartResult(part2, 50.0f, EPartDirective.CONFIRM);
        PartDiagnosticResult pr3 = createPartResult(part3, 30.0f, EPartDirective.FULL_PART);

        UserAbility uaStrong = new UserAbility();
        uaStrong.setAbility(abStrong);
        uaStrong.setPart(part2);
        uaStrong.setStatus(EAbilityStatus.STABLE);

        UserAbility uaWeak = new UserAbility();
        uaWeak.setAbility(abWeak);
        uaWeak.setPart(part2);
        uaWeak.setStatus(EAbilityStatus.WEAK);

        DiagnosticResultDetailResponse detail = analysisService.buildDetailReport(
                createAttempt(502L),
                List.of(pr2, pr3),
                List.of(a1, a2, a3),
                List.of(q1, q2, q3),
                List.of(uaStrong, uaWeak),
                List.of(),
                null,
                null,
                Collections.emptyMap(),
                false
        );

        assertThat(detail.getPassedParts()).isEmpty();
        assertThat(detail.getExemptedAbilities())
                .extracting(PartAbilityBreakdownResponse::getAbilityName)
                .containsExactly("Wh-Questions Reflex");
        assertThat(detail.getWeakAbilities())
                .extracting(PartAbilityBreakdownResponse::getAbilityName)
                .containsExactlyInAnyOrder("Indirect Responses", "Specific Details");
    }

    @Test
    void buildDetailReport_usesEtsConversionTableAndRoundsEachSectionToMultipleOf5() {
        Part part1 = createPart(1L, "Part 1: Photographs");
        Part part5 = createPart(5L, "Part 5: Incomplete Sentences");

        Question qL1 = createQuestion(1L, part1, createAbility(10L, "L1"));
        Question qL2 = createQuestion(2L, part1, createAbility(10L, "L1"));
        Question qR1 = createQuestion(3L, part5, createAbility(50L, "R1"));
        Question qR2 = createQuestion(4L, part5, createAbility(50L, "R1"));

        ToeicScoreConversion conv50 = new ToeicScoreConversion();
        conv50.setCorrectCount(50);
        conv50.setListeningScore(250);
        conv50.setReadingScore(220);
        Map<Integer, ToeicScoreConversion> table = ToeicScoreCalculator.toConversionMap(List.of(conv50));

        DiagnosticResultDetailResponse detail = analysisService.buildDetailReport(
                createAttempt(503L),
                List.of(
                        createPartResult(part1, 50.0f, EPartDirective.CONFIRM),
                        createPartResult(part5, 50.0f, EPartDirective.CONFIRM)
                ),
                List.of(
                        createAnswer(qL1, true),
                        createAnswer(qL2, false),
                        createAnswer(qR1, true),
                        createAnswer(qR2, false)
                ),
                List.of(qL1, qL2, qR1, qR2),
                List.of(),
                List.of(),
                null,
                null,
                table,
                false
        );

        // 50% Listening (250) + 50% Reading (220) theo bảng ETS -> Tổng = 470
        assertThat(detail.getSectionScores().getListening()).isEqualTo(250);
        assertThat(detail.getSectionScores().getReading()).isEqualTo(220);
        assertThat(detail.getPredictedScore()).isEqualTo(470);
    }

    private Part createPart(Long id, String name) {
        Part part = new Part();
        part.setId(id);
        part.setName(name);
        return part;
    }

    private Ability createAbility(Long id, String name) {
        Ability ability = new Ability();
        ability.setId(id);
        ability.setName(name);
        return ability;
    }

    private Question createQuestion(Long id, Part part, Ability ability) {
        Question q = new Question();
        q.setId(id);
        q.setPart(part);
        QuestionAbility qa = new QuestionAbility();
        qa.setAbility(ability);
        q.setQuestionAbilities(List.of(qa));
        return q;
    }

    private DiagnosticAnswer createAnswer(Question q, boolean isCorrect) {
        DiagnosticAnswer ans = new DiagnosticAnswer();
        ans.setQuestion(q);
        ans.setIsCorrect(isCorrect);
        return ans;
    }

    private PartDiagnosticResult createPartResult(Part part, float score, EPartDirective directive) {
        PartDiagnosticResult pr = new PartDiagnosticResult();
        pr.setPart(part);
        pr.setScore(score);
        pr.setDirective(directive);
        return pr;
    }

    private DiagnosticAttempt createAttempt(Long id) {
        DiagnosticTest test = new DiagnosticTest();
        test.setId(1L);
        test.setTitle("Bài thi chẩn đoán đầu vào");

        DiagnosticAttempt attempt = new DiagnosticAttempt();
        attempt.setId(id);
        attempt.setDiagnosticTest(test);
        attempt.setCompletedAt(LocalDateTime.now());
        attempt.setDurationSeconds(1200);
        return attempt;
    }
}
