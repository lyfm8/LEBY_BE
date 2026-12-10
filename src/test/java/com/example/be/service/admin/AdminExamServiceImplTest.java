package com.example.be.service.admin;

import com.example.be.dto.request.diagnostic.AutoSelectQuestionsRequest;
import com.example.be.dto.request.diagnostic.CreateExamRequest;
import com.example.be.dto.request.diagnostic.UpdateExamRequest;
import com.example.be.dto.response.diagnostic.AutoSelectQuestionsResponse;
import com.example.be.dto.response.diagnostic.ExamDetailResponse;
import com.example.be.dto.response.diagnostic.ExamMatrixAvailabilityResponse;
import com.example.be.dto.response.diagnostic.ExamQuestionItemResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.content.Part;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.question.DiagnosticTestQuestion;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.enums.ability.ESection;
import com.example.be.enums.diagnostic.EExamStatus;
import com.example.be.enums.diagnostic.EExamTag;
import com.example.be.enums.diagnostic.ETestType;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.mapper.diagnostic.ExamMapper;
import com.example.be.repository.ability.AbilityRepository;
import com.example.be.repository.diagnostic.DiagnosticAttemptRepository;
import com.example.be.repository.diagnostic.DiagnosticTestRepository;
import com.example.be.repository.question.QuestionAbilityRepository;
import com.example.be.repository.question.QuestionRepository;
import com.example.be.repository.setting.AbilityEvaluationRuleRepository;
import com.example.be.service.admin.implement.AdminExamServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminExamServiceImplTest {

    @Mock
    private DiagnosticTestRepository diagnosticTestRepository;
    @Mock
    private DiagnosticAttemptRepository diagnosticAttemptRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private AbilityRepository abilityRepository;
    @Mock
    private QuestionAbilityRepository questionAbilityRepository;
    @Mock
    private AbilityEvaluationRuleRepository abilityEvaluationRuleRepository;

    @Spy
    private ExamMapper examMapper = new ExamMapper();

    @InjectMocks
    private AdminExamServiceImpl adminExamService;

    @Test
    void getMatrixAvailability_shouldIncludeMinEvidenceCountFromRulesWithFallback() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Part part2 = createPart(2L, "Part 2", ESection.LISTENING);
        Ability ab1 = createAbility(1L, "Human Actions", part1);
        Ability ab2 = createAbility(2L, "Wh-Questions", part2);

        AbilityEvaluationRule rule1 = new AbilityEvaluationRule();
        rule1.setAbility(ab1);
        rule1.setMinEvidenceCount(4);

        when(questionRepository.countPlayableQuestionsByPartId(anyLong())).thenReturn(10L);
        when(abilityEvaluationRuleRepository.findAllWithDetails()).thenReturn(List.of(rule1));
        when(abilityRepository.findAll()).thenReturn(List.of(ab1, ab2));
        when(questionAbilityRepository.countByAbilityId(1L)).thenReturn(8L);
        when(questionAbilityRepository.countByAbilityId(2L)).thenReturn(6L);

        ExamMatrixAvailabilityResponse result = adminExamService.getMatrixAvailability();

        assertThat(result.getAbilities()).hasSize(2);
        assertThat(result.getAbilities().get(0).getMinEvidenceCount()).isEqualTo(4);
        assertThat(result.getAbilities().get(0).getAvailableQuestionCount()).isEqualTo(8);
        assertThat(result.getAbilities().get(1).getMinEvidenceCount()).isEqualTo(3);
        assertThat(result.getAbilities().get(1).getAvailableQuestionCount()).isEqualTo(6);
    }

    @Test
    void autoSelectQuestions_diagnosticDefault48_shouldPickMinEvidencePerAbilityAndMapAbilities() {
        List<Ability> abilities = createSixteenAbilitiesAcrossSevenParts();
        List<AbilityEvaluationRule> rules = createRules(abilities, 3);
        List<Question> pool = createPlayablePool(abilities, 5);

        when(abilityRepository.findAll()).thenReturn(abilities);
        when(abilityEvaluationRuleRepository.findAllWithDetails()).thenReturn(rules);
        when(questionRepository.findAllPlayableWithAbilitiesAndPart()).thenReturn(pool);
        stubPoolLookup(pool);

        AutoSelectQuestionsRequest request = AutoSelectQuestionsRequest.builder()
                .testType(ETestType.DIAGNOSTIC)
                .build();

        AutoSelectQuestionsResponse response = adminExamService.autoSelectQuestions(request);

        assertThat(response.getTotalSelected()).isEqualTo(48);
        assertThat(response.getQuestions()).hasSize(48);
        assertThat(response.getQuestionIds()).doesNotHaveDuplicates();

        Map<Integer, Long> countByPart = response.getQuestions().stream()
                .collect(Collectors.groupingBy(ExamQuestionItemResponse::getPartNumber, Collectors.counting()));
        assertThat(countByPart).containsEntry(1, 6L)
                .containsEntry(2, 9L)
                .containsEntry(3, 6L)
                .containsEntry(4, 6L)
                .containsEntry(5, 9L)
                .containsEntry(6, 6L)
                .containsEntry(7, 6L);

        assertThat(response.getQuestions())
                .allSatisfy(item -> assertThat(item.getAbilityNames()).isNotEmpty());
    }

    @Test
    void autoSelectQuestions_diagnosticWith60Questions_shouldDistributeExtraAcrossParts() {
        List<Ability> abilities = createSixteenAbilitiesAcrossSevenParts();
        List<AbilityEvaluationRule> rules = createRules(abilities, 3);
        List<Question> pool = createPlayablePool(abilities, 8);

        when(abilityRepository.findAll()).thenReturn(abilities);
        when(abilityEvaluationRuleRepository.findAllWithDetails()).thenReturn(rules);
        when(questionRepository.findAllPlayableWithAbilitiesAndPart()).thenReturn(pool);
        stubPoolLookup(pool);

        AutoSelectQuestionsRequest request = AutoSelectQuestionsRequest.builder()
                .testType(ETestType.DIAGNOSTIC)
                .totalQuestions(60)
                .build();

        AutoSelectQuestionsResponse response = adminExamService.autoSelectQuestions(request);

        assertThat(response.getTotalSelected()).isEqualTo(60);
        Map<Integer, Long> countByPart = response.getQuestions().stream()
                .collect(Collectors.groupingBy(ExamQuestionItemResponse::getPartNumber, Collectors.counting()));
        assertThat(countByPart.keySet()).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7);
        assertThat(countByPart.get(7)).isGreaterThan(6L);
    }

    @Test
    void autoSelectQuestions_diagnosticInsufficientAbilityQuestions_shouldThrow() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Ability ab1 = createAbility(1L, "Human Actions", part1);
        AbilityEvaluationRule rule1 = new AbilityEvaluationRule();
        rule1.setAbility(ab1);
        rule1.setMinEvidenceCount(3);

        List<Question> pool = createPlayablePool(List.of(ab1), 2);

        when(abilityRepository.findAll()).thenReturn(List.of(ab1));
        when(abilityEvaluationRuleRepository.findAllWithDetails()).thenReturn(List.of(rule1));
        when(questionRepository.findAllPlayableWithAbilitiesAndPart()).thenReturn(pool);

        AutoSelectQuestionsRequest request = AutoSelectQuestionsRequest.builder()
                .testType(ETestType.DIAGNOSTIC)
                .totalQuestions(3)
                .build();

        assertThatThrownBy(() -> adminExamService.autoSelectQuestions(request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.QUESTION_BANK_NOT_ENOUGH));
    }

    @Test
    void autoSelectQuestions_diagnosticBelowMinimumTarget_shouldSelectRequestedCount() {
        List<Ability> abilities = createSixteenAbilitiesAcrossSevenParts();
        List<AbilityEvaluationRule> rules = createRules(abilities, 3);
        List<Question> pool = createPlayablePool(abilities, 5);

        when(abilityRepository.findAll()).thenReturn(abilities);
        when(abilityEvaluationRuleRepository.findAllWithDetails()).thenReturn(rules);
        when(questionRepository.findAllPlayableWithAbilitiesAndPart()).thenReturn(pool);
        stubPoolLookup(pool);

        AutoSelectQuestionsRequest request = AutoSelectQuestionsRequest.builder()
                .testType(ETestType.DIAGNOSTIC)
                .totalQuestions(24)
                .build();

        AutoSelectQuestionsResponse response = adminExamService.autoSelectQuestions(request);

        assertThat(response.getTotalSelected()).isEqualTo(24);
        assertThat(response.getQuestionIds()).doesNotHaveDuplicates();
    }

    @Test
    void updateExam_metadataOnlyChange_shouldSkipClearAndFlush() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);
        Question q2 = createSimpleQuestion(102L, "Q2", part1);

        DiagnosticTest exam = createExamWithQuestions(10L, EExamStatus.ARCHIVE, List.of(
                createTestQuestion(2, q2),
                createTestQuestion(1, q1)
        ));

        when(diagnosticTestRepository.findById(10L)).thenReturn(Optional.of(exam));
        when(diagnosticAttemptRepository.existsByDiagnosticTestId(10L)).thenReturn(false);
        when(abilityRepository.findAll()).thenReturn(List.of());
        when(diagnosticTestRepository.save(any(DiagnosticTest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(questionAbilityRepository.findWithAbilityByQuestionIdIn(anyList())).thenReturn(List.of());

        UpdateExamRequest request = UpdateExamRequest.builder()
                .title("Đề chẩn đoán đã đổi tên")
                .description("Mô tả mới")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(45)
                .questionIds(List.of(101L, 102L))
                .isDraft(false)
                .build();

        ExamDetailResponse response = adminExamService.updateExam(10L, request, "Admin");

        assertThat(response.getTitle()).isEqualTo("Đề chẩn đoán đã đổi tên");
        assertThat(response.getQuestions()).hasSize(2);
        verify(diagnosticTestRepository, never()).saveAndFlush(any(DiagnosticTest.class));
        verify(questionRepository, never()).findAllById(anyList());
    }

    @Test
    void updateExam_questionsChangedWithoutAttempts_shouldFlushDeleteBeforeReattaching() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);
        Question q2 = createSimpleQuestion(102L, "Q2", part1);
        Question q3 = createSimpleQuestion(103L, "Q3", part1);

        DiagnosticTest exam = createExamWithQuestions(11L, EExamStatus.DRAFT, List.of(
                createTestQuestion(1, q1),
                createTestQuestion(2, q2)
        ));

        when(diagnosticTestRepository.findById(11L)).thenReturn(Optional.of(exam));
        when(diagnosticAttemptRepository.existsByDiagnosticTestId(11L)).thenReturn(false);
        when(abilityRepository.findAll()).thenReturn(List.of());
        when(diagnosticTestRepository.saveAndFlush(any(DiagnosticTest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(questionRepository.findAllById(List.of(101L, 103L))).thenReturn(List.of(q1, q3));
        when(diagnosticTestRepository.save(any(DiagnosticTest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(questionAbilityRepository.findWithAbilityByQuestionIdIn(anyList())).thenReturn(List.of());

        UpdateExamRequest request = UpdateExamRequest.builder()
                .title("Đề đã cập nhật câu hỏi")
                .description("Mô tả")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(40)
                .questionIds(List.of(101L, 103L))
                .isDraft(false)
                .build();

        ExamDetailResponse response = adminExamService.updateExam(11L, request, "Admin");

        assertThat(response.getExamStatus()).isEqualTo(EExamStatus.ARCHIVE);
        assertThat(response.getQuestions()).extracting(ExamQuestionItemResponse::getQuestionId)
                .containsExactly(101L, 103L);
        verify(diagnosticTestRepository).saveAndFlush(exam);
    }

    @Test
    void updateExam_withAttempts_shouldAllowMetadataEditEvenWhenEntityListUnsorted() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);
        Question q2 = createSimpleQuestion(102L, "Q2", part1);

        DiagnosticTest exam = createExamWithQuestions(12L, EExamStatus.ACTIVE, List.of(
                createTestQuestion(2, q2),
                createTestQuestion(1, q1)
        ));

        when(diagnosticTestRepository.findById(12L)).thenReturn(Optional.of(exam));
        when(diagnosticAttemptRepository.existsByDiagnosticTestId(12L)).thenReturn(true);
        when(abilityRepository.findAll()).thenReturn(List.of());
        when(diagnosticTestRepository.save(any(DiagnosticTest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(questionAbilityRepository.findWithAbilityByQuestionIdIn(anyList())).thenReturn(List.of());

        UpdateExamRequest request = UpdateExamRequest.builder()
                .title("Đề ACTIVE sửa tên")
                .description("Cập nhật mô tả")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(45)
                .questionIds(List.of(101L, 102L))
                .isDraft(false)
                .build();

        ExamDetailResponse response = adminExamService.updateExam(12L, request, "Admin");

        assertThat(response.getTitle()).isEqualTo("Đề ACTIVE sửa tên");
        assertThat(response.getExamStatus()).isEqualTo(EExamStatus.ACTIVE);
        verify(diagnosticTestRepository, never()).saveAndFlush(any(DiagnosticTest.class));
    }

    @Test
    void updateExam_withAttemptsAndChangedQuestions_shouldThrowExamInUse() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);

        DiagnosticTest exam = createExamWithQuestions(13L, EExamStatus.ACTIVE, List.of(
                createTestQuestion(1, q1)
        ));

        when(diagnosticTestRepository.findById(13L)).thenReturn(Optional.of(exam));
        when(diagnosticAttemptRepository.existsByDiagnosticTestId(13L)).thenReturn(true);

        UpdateExamRequest request = UpdateExamRequest.builder()
                .title("Đề đang dùng")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(45)
                .questionIds(List.of(999L))
                .isDraft(false)
                .build();

        assertThatThrownBy(() -> adminExamService.updateExam(13L, request, "Admin"))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.EXAM_IN_USE));
    }

    @Test
    void updateExam_activeExamDemotedToDraft_shouldThrowBadRequest() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);

        DiagnosticTest exam = createExamWithQuestions(14L, EExamStatus.ACTIVE, List.of(
                createTestQuestion(1, q1)
        ));

        when(diagnosticTestRepository.findById(14L)).thenReturn(Optional.of(exam));
        when(diagnosticAttemptRepository.existsByDiagnosticTestId(14L)).thenReturn(false);

        UpdateExamRequest request = UpdateExamRequest.builder()
                .title("Đề đang hoạt động")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(45)
                .questionIds(List.of(101L))
                .isDraft(true)
                .build();

        assertThatThrownBy(() -> adminExamService.updateExam(14L, request, "Admin"))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
    }

    @Test
    void activateExam_draftEmptyExam_shouldThrowBadRequestWithoutArchivingOldActive() {
        DiagnosticTest draftExam = createExamWithQuestions(20L, EExamStatus.DRAFT, List.of());

        when(diagnosticTestRepository.findById(20L)).thenReturn(Optional.of(draftExam));

        assertThatThrownBy(() -> adminExamService.activateExam(20L, "Admin"))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));

        verify(diagnosticTestRepository, never()).findFirstByTestTypeAndExamStatus(any(), any());
        verify(diagnosticTestRepository, never()).save(any(DiagnosticTest.class));
    }

    @Test
    void activateExam_archiveEmptyExam_shouldThrowInvalidMatrix() {
        DiagnosticTest emptyArchiveExam = createExamWithQuestions(21L, EExamStatus.ARCHIVE, List.of());

        when(diagnosticTestRepository.findById(21L)).thenReturn(Optional.of(emptyArchiveExam));

        assertThatThrownBy(() -> adminExamService.activateExam(21L, "Admin"))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.EXAM_INVALID_MATRIX));

        verify(diagnosticTestRepository, never()).findFirstByTestTypeAndExamStatus(any(), any());
        verify(diagnosticTestRepository, never()).save(any(DiagnosticTest.class));
    }

    @Test
    void activateExam_validArchiveDiagnosticExam_shouldArchiveOldActiveAndActivateNew() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Ability ab1 = createAbility(1L, "Human Actions", part1);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);

        DiagnosticTest newExam = createExamWithQuestions(22L, EExamStatus.ARCHIVE, List.of(
                createTestQuestion(1, q1)
        ));
        DiagnosticTest oldActive = createExamWithQuestions(99L, EExamStatus.ACTIVE, List.of(
                createTestQuestion(1, q1)
        ));

        when(diagnosticTestRepository.findById(22L)).thenReturn(Optional.of(newExam));
        when(abilityRepository.findAll()).thenReturn(List.of(ab1));
        when(questionAbilityRepository.findDistinctAbilityIdsByQuestionIdIn(List.of(101L))).thenReturn(List.of(1L));
        when(diagnosticTestRepository.findFirstByTestTypeAndExamStatus(ETestType.DIAGNOSTIC, EExamStatus.ACTIVE))
                .thenReturn(Optional.of(oldActive));

        adminExamService.activateExam(22L, "Admin");

        assertThat(oldActive.getExamStatus()).isEqualTo(EExamStatus.ARCHIVE);
        assertThat(newExam.getExamStatus()).isEqualTo(EExamStatus.ACTIVE);
        verify(diagnosticTestRepository).save(oldActive);
        verify(diagnosticTestRepository).save(newExam);
    }

    @Test
    void createExam_duplicateQuestionIds_deduplicatesPreservingOrder() {
        Part part1 = createPart(1L, "Part 1", ESection.LISTENING);
        Question q1 = createSimpleQuestion(101L, "Q1", part1);
        Question q2 = createSimpleQuestion(102L, "Q2", part1);

        when(questionRepository.findAllById(List.of(101L, 102L))).thenReturn(List.of(q1, q2));
        when(diagnosticTestRepository.save(any(DiagnosticTest.class))).thenAnswer(inv -> {
            DiagnosticTest saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });
        when(questionAbilityRepository.findWithAbilityByQuestionIdIn(anyList())).thenReturn(List.of());

        CreateExamRequest request = CreateExamRequest.builder()
                .title("Đề nháp trùng ID")
                .testType(ETestType.DIAGNOSTIC)
                .durationMinutes(45)
                .questionIds(List.of(101L, 102L, 101L))
                .isDraft(true)
                .build();

        ExamDetailResponse response = adminExamService.createExam(request, "Admin");

        assertThat(response.getQuestions()).hasSize(2);
        assertThat(response.getQuestions().stream().map(ExamQuestionItemResponse::getQuestionId).toList())
                .containsExactly(101L, 102L);
    }

    private Question createSimpleQuestion(Long id, String name, Part part) {
        Question q = new Question();
        q.setId(id);
        q.setName(name);
        q.setPart(part);
        q.setSections(part.getSections());
        q.setDifficulty(2);
        return q;
    }

    private DiagnosticTestQuestion createTestQuestion(int orderNo, Question question) {
        DiagnosticTestQuestion dtq = new DiagnosticTestQuestion();
        dtq.setOrderNo(orderNo);
        dtq.setPoints(5);
        dtq.setQuestion(question);
        return dtq;
    }

    private DiagnosticTest createExamWithQuestions(Long id, EExamStatus status, List<DiagnosticTestQuestion> questions) {
        DiagnosticTest exam = new DiagnosticTest();
        exam.setId(id);
        exam.setTitle("Original Title");
        exam.setDescription("Original Desc");
        exam.setTestType(ETestType.DIAGNOSTIC);
        exam.setExamTag(EExamTag.PRACTICE);
        exam.setExamStatus(status);
        exam.setDurationMinutes(40);
        exam.setTestQuestions(new ArrayList<>(questions));
        questions.forEach(tq -> tq.setDiagnosticTest(exam));
        return exam;
    }

    private Part createPart(Long id, String name, ESection section) {
        Part part = new Part();
        part.setId(id);
        part.setName(name);
        part.setSections(section);
        return part;
    }

    private Ability createAbility(Long id, String name, Part part) {
        Ability ability = new Ability();
        ability.setId(id);
        ability.setName(name);
        ability.setPart(part);
        ability.setSections(part.getSections());
        return ability;
    }

    private List<Ability> createSixteenAbilitiesAcrossSevenParts() {
        int[] abilitiesPerPart = {2, 3, 2, 2, 3, 2, 2};
        List<Ability> abilities = new ArrayList<>();
        long abilityId = 1L;
        for (int partNo = 1; partNo <= 7; partNo++) {
            ESection section = partNo <= 4 ? ESection.LISTENING : ESection.READING;
            Part part = createPart((long) partNo, "Part " + partNo, section);
            for (int i = 0; i < abilitiesPerPart[partNo - 1]; i++) {
                abilities.add(createAbility(abilityId, "Ability " + abilityId, part));
                abilityId++;
            }
        }
        return abilities;
    }

    private List<AbilityEvaluationRule> createRules(List<Ability> abilities, int minEvidenceCount) {
        List<AbilityEvaluationRule> rules = new ArrayList<>();
        for (Ability ab : abilities) {
            AbilityEvaluationRule rule = new AbilityEvaluationRule();
            rule.setAbility(ab);
            rule.setMinEvidenceCount(minEvidenceCount);
            rule.setDevelopingThreshold(50f);
            rule.setStableThreshold(75f);
            rules.add(rule);
        }
        return rules;
    }

    private List<Question> createPlayablePool(List<Ability> abilities, int questionsPerAbility) {
        List<Question> pool = new ArrayList<>();
        long qId = 1L;
        for (Ability ab : abilities) {
            for (int i = 0; i < questionsPerAbility; i++) {
                Question q = new Question();
                q.setId(qId);
                q.setName("Question " + qId);
                q.setPart(ab.getPart());
                q.setSections(ab.getSections());
                q.setDifficulty(3);

                QuestionAbility qa = new QuestionAbility();
                qa.setQuestion(q);
                qa.setAbility(ab);
                q.setQuestionAbilities(List.of(qa));

                pool.add(q);
                qId++;
            }
        }
        return pool;
    }

    private void stubPoolLookup(List<Question> pool) {
        when(questionRepository.findAllWithAbilitiesByIdIn(anyList())).thenAnswer(inv -> {
            List<Long> ids = inv.getArgument(0);
            return pool.stream().filter(q -> ids.contains(q.getId())).toList();
        });
    }
}
