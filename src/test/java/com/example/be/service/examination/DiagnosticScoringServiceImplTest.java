package com.example.be.service.examination;

import com.example.be.dto.request.diagnostic.SaveDiagnosticDraftRequest;
import com.example.be.dto.request.diagnostic.StartDiagnosticRequest;
import com.example.be.dto.request.diagnostic.SubmitDiagnosticRequest;
import com.example.be.dto.request.diagnostic.SyncDiagnosticTimerRequest;
import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.dto.response.diagnostic.DiagnosticResultResponse;
import com.example.be.dto.response.diagnostic.DiagnosticReviewResponse;
import com.example.be.dto.response.diagnostic.DiagnosticRoomResponse;
import com.example.be.dto.response.diagnostic.PartResultResponse;
import com.example.be.dto.response.diagnostic.StartDiagnosticResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.ability.UserAbility;
import com.example.be.entity.content.Part;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.DiagnosticTestQuestion;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.setting.TargetPartThreshold;
import com.example.be.entity.user.TargetProfile;
import com.example.be.entity.user.User;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EAttemptStatus;
import com.example.be.enums.diagnostic.EExamStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import com.example.be.enums.diagnostic.ETestType;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.mapper.diagnostic.DiagnosticResultMapper;
import com.example.be.mapper.diagnostic.DiagnosticReviewMapper;
import com.example.be.mapper.diagnostic.DiagnosticRoomMapper;
import com.example.be.mapper.question.ExamQuestionMapper;
import com.example.be.repository.ability.UserAbilityRepository;
import com.example.be.repository.content.LearningPathRepository;
import com.example.be.repository.content.PartRepository;
import com.example.be.repository.diagnostic.DiagnosticAnswerRepository;
import com.example.be.repository.diagnostic.DiagnosticAttemptRepository;
import com.example.be.repository.diagnostic.DiagnosticTestRepository;
import com.example.be.repository.diagnostic.PartDiagnosticResultRepository;
import com.example.be.repository.question.DiagnosticTestQuestionRepository;
import com.example.be.repository.question.QuestionRepository;
import com.example.be.repository.setting.AbilityEvaluationRuleRepository;
import com.example.be.repository.setting.TargetPartThresholdRepository;
import com.example.be.repository.setting.ToeicScoreConversionRepository;
import com.example.be.repository.user.TargetProfileRepository;
import com.example.be.repository.user.UserRepository;
import com.example.be.service.adaptive.service.AdaptivePathGeneratorService;
import com.example.be.service.examination.implement.DiagnosticReportAnalysisServiceImpl;
import com.example.be.service.examination.implement.DiagnosticScoringServiceImpl;
import com.example.be.service.examination.service.DiagnosticReportAnalysisService;
import com.example.be.service.examination.util.ToeicScoreCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test cho DiagnosticScoringServiceImpl.
 * Kiểm tra luồng mở phòng thi (UC06), resume, BR02, chấm điểm 2 tầng,
 * phân loại UserAbility và xuất báo cáo UC07.
 */
@ExtendWith(MockitoExtension.class)
class DiagnosticScoringServiceImplTest {

    @Mock private DiagnosticTestRepository diagnosticTestRepo;
    @Mock private DiagnosticAttemptRepository diagnosticAttemptRepo;
    @Mock private DiagnosticTestQuestionRepository diagnosticTestQuestionRepo;
    @Mock private PartDiagnosticResultRepository partDiagnosticResultRepo;
    @Mock private DiagnosticAnswerRepository diagnosticAnswerRepo;
    @Mock private QuestionRepository questionRepo;
    @Mock private TargetPartThresholdRepository targetPartThresholdRepo;
    @Mock private AbilityEvaluationRuleRepository abilityRuleRepo;
    @Mock private ToeicScoreConversionRepository toeicScoreConversionRepo;
    @Mock private UserAbilityRepository userAbilityRepo;
    @Mock private UserRepository userRepo;
    @Mock private TargetProfileRepository targetProfileRepo;
    @Mock private PartRepository partRepo;
    @Mock private LearningPathRepository learningPathRepo;
    @Mock private AdaptivePathGeneratorService adaptivePathGeneratorService;

    @Spy private ObjectMapper objectMapper = new ObjectMapper();
    @Spy private ExamQuestionMapper examQuestionMapper = new ExamQuestionMapper(objectMapper);
    @Spy private DiagnosticRoomMapper diagnosticRoomMapper = new DiagnosticRoomMapper(examQuestionMapper);
    @Spy private DiagnosticReportAnalysisService diagnosticReportAnalysisService =
            new DiagnosticReportAnalysisServiceImpl(new ToeicScoreCalculator(), new DiagnosticResultMapper());
    @Spy private DiagnosticReviewMapper diagnosticReviewMapper =
            new DiagnosticReviewMapper(diagnosticRoomMapper, examQuestionMapper);

    @InjectMocks
    private DiagnosticScoringServiceImpl service;

    @Captor
    private ArgumentCaptor<List<UserAbility>> userAbilitiesCaptor;

    @Captor
    private ArgumentCaptor<DiagnosticAttempt> attemptCaptor;

    @Captor
    private ArgumentCaptor<List<DiagnosticAnswer>> draftAnswersCaptor;

    private User student;
    private TargetProfile target650;
    private DiagnosticTest diagnosticTest;
    private DiagnosticAttempt attempt;
    private Part part1;
    private Ability ability1;
    private Question question;

    @BeforeEach
    void setUp() {
        target650 = new TargetProfile();
        target650.setId(5L);
        target650.setTargetTotalScore(650);
        target650.setStatus(true);

        student = new User();
        student.setId(1L);
        student.setTargetProfile(target650);

        part1 = new Part();
        part1.setId(1L);
        part1.setName("Part 1 - Photographs");

        ability1 = new Ability();
        ability1.setId(10L);
        ability1.setName("Nghe tranh có người");

        diagnosticTest = new DiagnosticTest();
        diagnosticTest.setId(100L);
        diagnosticTest.setTitle("Bài thi chẩn đoán đầu vào");
        diagnosticTest.setTestType(ETestType.DIAGNOSTIC);
        diagnosticTest.setExamStatus(EExamStatus.ACTIVE);
        diagnosticTest.setDurationMinutes(60);
        diagnosticTest.setTestQuestions(Collections.emptyList());

        attempt = new DiagnosticAttempt();
        attempt.setId(200L);
        attempt.setUser(student);
        attempt.setDiagnosticTest(diagnosticTest);
        attempt.setTargetProfile(target650);
        attempt.setStatus(EAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(5));

        QuestionAbility qa = new QuestionAbility();
        qa.setAbility(ability1);

        question = new Question();
        question.setId(1L);
        question.setPart(part1);
        question.setCorrectAnswer("{\"selected\":\"A\"}");
        question.setQuestionAbilities(List.of(qa));
    }

    // =========================================================================
    // TEST startDiagnostic (UC06 + BR02)
    // =========================================================================

    @Test
    void startDiagnostic_success() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findById(100L)).thenReturn(Optional.of(diagnosticTest));
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        StartDiagnosticRequest req = new StartDiagnosticRequest();
        req.setDiagnosticTestId(100L);

        StartDiagnosticResponse resp = service.startDiagnostic(1L, req);

        assertThat(resp.getAttemptId()).isEqualTo(200L);
        assertThat(resp.getDurationMinutes()).isEqualTo(60);
        assertThat(resp.getTargetProfileId()).isEqualTo(5L);
    }

    @Test
    void startDiagnostic_resolvesActiveDiagnosticTestWhenIdOmitted() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findFirstByTestTypeAndExamStatus(ETestType.DIAGNOSTIC, EExamStatus.ACTIVE))
                .thenReturn(Optional.of(diagnosticTest));
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        StartDiagnosticResponse resp = service.startDiagnostic(1L, new StartDiagnosticRequest());

        assertThat(resp.getDiagnosticTestId()).isEqualTo(100L);
    }

    @Test
    void startDiagnostic_noActiveTest_throwsExamNotActive() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findFirstByTestTypeAndExamStatus(ETestType.DIAGNOSTIC, EExamStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.startDiagnostic(1L, new StartDiagnosticRequest()))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXAM_NOT_ACTIVE);
    }

    @Test
    void startDiagnostic_wrongTestType_throwsBadRequest() {
        diagnosticTest.setTestType(ETestType.FULL_MOCK_TEST);
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findById(100L)).thenReturn(Optional.of(diagnosticTest));

        StartDiagnosticRequest req = new StartDiagnosticRequest();
        req.setDiagnosticTestId(100L);

        assertThatThrownBy(() -> service.startDiagnostic(1L, req))
                .isInstanceOf(BaseException.class);
    }

    @Test
    void startDiagnostic_alreadyCompletedBefore_throwsBr02Conflict() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findById(100L)).thenReturn(Optional.of(diagnosticTest));
        when(diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndStatusIn(
                eq(1L),
                eq(ETestType.DIAGNOSTIC),
                argThat(statuses -> statuses.contains(EAttemptStatus.SUBMITTED))))
                .thenReturn(true);

        StartDiagnosticRequest req = new StartDiagnosticRequest();
        req.setDiagnosticTestId(100L);

        assertThatThrownBy(() -> service.startDiagnostic(1L, req))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_ALREADY_COMPLETED);
    }

    @Test
    void startDiagnostic_forceRetakeBeforeViewingReview_createsNewAttemptWithInitialRemainingSeconds() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findById(100L)).thenReturn(Optional.of(diagnosticTest));
        when(diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndHasViewedReviewTrue(1L, ETestType.DIAGNOSTIC))
                .thenReturn(false);
        when(diagnosticAttemptRepo.save(any())).thenAnswer(invocation -> {
            DiagnosticAttempt saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(300L);
            }
            return saved;
        });

        StartDiagnosticRequest req = new StartDiagnosticRequest();
        req.setDiagnosticTestId(100L);
        req.setForceRetake(true);

        StartDiagnosticResponse resp = service.startDiagnostic(1L, req);

        assertThat(resp.getAttemptId()).isEqualTo(300L);
        verify(diagnosticAttemptRepo).save(attemptCaptor.capture());
        assertThat(attemptCaptor.getValue().getRemainingSeconds()).isEqualTo(3600);
        verify(diagnosticAttemptRepo, never()).existsByUserIdAndDiagnosticTestTestTypeAndStatusIn(anyLong(), any(), any());
    }

    @Test
    void startDiagnostic_forceRetakeAfterViewingReview_throwsRetakeLocked() {
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findById(100L)).thenReturn(Optional.of(diagnosticTest));
        when(diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndHasViewedReviewTrue(1L, ETestType.DIAGNOSTIC))
                .thenReturn(true);

        StartDiagnosticRequest req = new StartDiagnosticRequest();
        req.setDiagnosticTestId(100L);
        req.setForceRetake(true);

        assertThatThrownBy(() -> service.startDiagnostic(1L, req))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_RETAKE_LOCKED_AFTER_REVIEW);
        verify(diagnosticAttemptRepo, never()).save(any());
    }

    @Test
    void startDiagnostic_changedAimOrDifferentTestAfterCompletion_blocksRetake() {
        TargetProfile target750 = new TargetProfile();
        target750.setId(6L);
        target750.setTargetTotalScore(750);
        target750.setStatus(true);
        student.setTargetProfile(target750);

        DiagnosticTest anotherDiagnosticTest = new DiagnosticTest();
        anotherDiagnosticTest.setId(202L);
        anotherDiagnosticTest.setTitle("Diagnostic 202");
        anotherDiagnosticTest.setTestType(ETestType.DIAGNOSTIC);
        anotherDiagnosticTest.setExamStatus(EExamStatus.ACTIVE);
        anotherDiagnosticTest.setDurationMinutes(60);

        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestRepo.findFirstByTestTypeAndExamStatus(ETestType.DIAGNOSTIC, EExamStatus.ACTIVE))
                .thenReturn(Optional.of(anotherDiagnosticTest));
        when(diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndStatusIn(
                eq(1L),
                eq(ETestType.DIAGNOSTIC),
                argThat(statuses -> statuses.contains(EAttemptStatus.SUBMITTED))))
                .thenReturn(true);

        assertThatThrownBy(() -> service.startDiagnostic(1L, new StartDiagnosticRequest()))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_ALREADY_COMPLETED);
    }

    // =========================================================================
    // TEST getExamForAttempt & getActiveSession
    // =========================================================================

    @Test
    void getExamForAttempt_success_returnsMappedQuestionsAndRemainingTime() {
        question.setQuestionData("{\"text\":\"Look at the picture.\",\"options\":[{\"key\":\"A\",\"text\":\"Man reading\"}]}");
        DiagnosticTestQuestion link = new DiagnosticTestQuestion();
        link.setOrderNo(1);
        link.setQuestion(question);

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L))
                .thenReturn(List.of(link));
        when(questionRepo.findAllWithMediasAndParentByIdIn(List.of(1L))).thenReturn(List.of(question));

        DiagnosticRoomResponse room = service.getExamForAttempt(1L, 200L);

        assertThat(room.getAttemptId()).isEqualTo(200L);
        assertThat(room.getQuestions()).hasSize(1);
        assertThat(room.getQuestions().get(0).getTitle()).isEqualTo("Look at the picture.");
        assertThat(room.getRemainingSeconds()).isGreaterThan(0L).isLessThanOrEqualTo(3600L);
    }

    @Test
    void getActiveSession_aimChanged_abandonsOldAttemptAndReturnsNull() {
        TargetProfile target750 = new TargetProfile();
        target750.setId(6L);
        target750.setTargetTotalScore(750);
        student.setTargetProfile(target750); // user đã đổi sang 750 nhưng attempt đang IN_PROGRESS cho 650 (id=5)

        when(diagnosticAttemptRepo.findTopByUserIdAndDiagnosticTestTestTypeAndStatusOrderByStartedAtDesc(
                1L, ETestType.DIAGNOSTIC, EAttemptStatus.IN_PROGRESS))
                .thenReturn(Optional.of(attempt));
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));

        DiagnosticRoomResponse resp = service.getActiveSession(1L);

        assertThat(resp).isNull();
        verify(diagnosticAttemptRepo).save(attemptCaptor.capture());
        assertThat(attemptCaptor.getValue().getStatus()).isEqualTo(EAttemptStatus.ABANDONED);
    }

    @Test
    void getExamForAttempt_usesFrozenRemainingSecondsWhenPresent() {
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(120)); // vượt quá 60 phút nếu tính theo đồng hồ thực
        attempt.setRemainingSeconds(1920); // nhưng server đã ngưng đọng ở mức 1920s

        DiagnosticTestQuestion link = new DiagnosticTestQuestion();
        link.setOrderNo(1);
        link.setQuestion(question);
        question.setQuestionData("{\"text\":\"Sample\",\"options\":[{\"key\":\"A\",\"text\":\"Opt\"}]}");

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L)).thenReturn(List.of(link));
        when(questionRepo.findAllWithMediasAndParentByIdIn(List.of(1L))).thenReturn(List.of(question));

        DiagnosticRoomResponse room = service.getExamForAttempt(1L, 200L);

        assertThat(room.getRemainingSeconds()).isEqualTo(1920L);
    }

    @Test
    void getExamForAttempt_includesSavedDraftAnswers() {
        question.setQuestionData("{\"text\":\"Sample\",\"options\":[{\"key\":\"A\",\"text\":\"Opt\"}]}");
        DiagnosticTestQuestion link = new DiagnosticTestQuestion();
        link.setOrderNo(1);
        link.setQuestion(question);

        DiagnosticAnswer savedDraft = new DiagnosticAnswer();
        savedDraft.setId(55L);
        savedDraft.setDiagnosticAttempt(attempt);
        savedDraft.setQuestion(question);
        savedDraft.setUserAnswer("{\"selected\":\"A\"}");
        savedDraft.setIsFlagged(true);

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L)).thenReturn(List.of(link));
        when(questionRepo.findAllWithMediasAndParentByIdIn(List.of(1L))).thenReturn(List.of(question));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L)).thenReturn(List.of(savedDraft));

        DiagnosticRoomResponse room = service.getExamForAttempt(1L, 200L);

        assertThat(room.getDraftAnswers()).hasSize(1);
        assertThat(room.getDraftAnswers().get(0).getQuestionId()).isEqualTo(1L);
        assertThat(room.getDraftAnswers().get(0).getOrderNo()).isEqualTo(1);
        assertThat(room.getDraftAnswers().get(0).getSelectedOption()).isEqualTo("A");
        assertThat(room.getDraftAnswers().get(0).getIsFlagged()).isTrue();
    }

    @Test
    void getActiveSession_includesSavedDraftAnswers() {
        question.setQuestionData("{\"text\":\"Active Q\",\"options\":[{\"key\":\"A\",\"text\":\"Opt\"}]}");
        DiagnosticTestQuestion link = new DiagnosticTestQuestion();
        link.setOrderNo(1);
        link.setQuestion(question);

        DiagnosticAnswer savedDraft = new DiagnosticAnswer();
        savedDraft.setId(56L);
        savedDraft.setDiagnosticAttempt(attempt);
        savedDraft.setQuestion(question);
        savedDraft.setUserAnswer(null);
        savedDraft.setIsFlagged(true);

        when(diagnosticAttemptRepo.findTopByUserIdAndDiagnosticTestTestTypeAndStatusOrderByStartedAtDesc(
                1L, ETestType.DIAGNOSTIC, EAttemptStatus.IN_PROGRESS))
                .thenReturn(Optional.of(attempt));
        when(userRepo.findWithTargetProfileById(1L)).thenReturn(Optional.of(student));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L)).thenReturn(List.of(link));
        when(questionRepo.findAllWithMediasAndParentByIdIn(List.of(1L))).thenReturn(List.of(question));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L)).thenReturn(List.of(savedDraft));

        DiagnosticRoomResponse room = service.getActiveSession(1L);

        assertThat(room).isNotNull();
        assertThat(room.getDraftAnswers()).hasSize(1);
        assertThat(room.getDraftAnswers().get(0).getSelectedOption()).isNull();
        assertThat(room.getDraftAnswers().get(0).getIsFlagged()).isTrue();
    }

    // =========================================================================
    // TEST saveDraftAnswers (BR12)
    // =========================================================================

    @Test
    void saveDraftAnswers_createsNewAndUpdatesExistingWithoutDuplicate() {
        Question q2 = createQuestion(2L, part1, ability1, "{\"key\":\"C\"}");
        DiagnosticTestQuestion link1 = new DiagnosticTestQuestion();
        link1.setOrderNo(1);
        link1.setQuestion(question);
        DiagnosticTestQuestion link2 = new DiagnosticTestQuestion();
        link2.setOrderNo(2);
        link2.setQuestion(q2);

        DiagnosticAnswer existingDraft = new DiagnosticAnswer();
        existingDraft.setId(88L);
        existingDraft.setDiagnosticAttempt(attempt);
        existingDraft.setQuestion(question);
        existingDraft.setUserAnswer("{\"selected\":\"B\"}");
        existingDraft.setIsCorrect(false);
        existingDraft.setIsFlagged(false);

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L))
                .thenReturn(List.of(link1, link2));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L))
                .thenReturn(List.of(existingDraft));

        SaveDiagnosticDraftRequest.DraftAnswerItem item1 = new SaveDiagnosticDraftRequest.DraftAnswerItem();
        item1.setQuestionId(1L);
        item1.setSelectedOption("a");
        item1.setIsFlagged(true);

        SaveDiagnosticDraftRequest.DraftAnswerItem item2 = new SaveDiagnosticDraftRequest.DraftAnswerItem();
        item2.setQuestionId(2L);
        item2.setSelectedOption("D");
        item2.setIsFlagged(false);

        SaveDiagnosticDraftRequest req = new SaveDiagnosticDraftRequest();
        req.setAttemptId(200L);
        req.setAnswers(List.of(item1, item2));

        service.saveDraftAnswers(1L, req);

        verify(diagnosticAnswerRepo).saveAll(draftAnswersCaptor.capture());
        List<DiagnosticAnswer> saved = draftAnswersCaptor.getValue();
        assertThat(saved).hasSize(2);

        DiagnosticAnswer updatedExisting = saved.stream()
                .filter(a -> a.getQuestion().getId().equals(1L))
                .findFirst()
                .orElseThrow();
        assertThat(updatedExisting.getId()).isEqualTo(88L);
        assertThat(updatedExisting.getUserAnswer()).isEqualTo("{\"selected\":\"A\"}");
        assertThat(updatedExisting.getIsCorrect()).isTrue();
        assertThat(updatedExisting.getIsFlagged()).isTrue();

        DiagnosticAnswer createdNew = saved.stream()
                .filter(a -> a.getQuestion().getId().equals(2L))
                .findFirst()
                .orElseThrow();
        assertThat(createdNew.getId()).isNull();
        assertThat(createdNew.getUserAnswer()).isEqualTo("{\"selected\":\"D\"}");
        assertThat(createdNew.getIsCorrect()).isFalse();
        assertThat(createdNew.getIsFlagged()).isFalse();
    }

    @Test
    void saveDraftAnswers_clearsSelectedOptionWhilePreservingFlag() {
        DiagnosticTestQuestion link1 = new DiagnosticTestQuestion();
        link1.setOrderNo(1);
        link1.setQuestion(question);

        DiagnosticAnswer existingDraft = new DiagnosticAnswer();
        existingDraft.setId(89L);
        existingDraft.setDiagnosticAttempt(attempt);
        existingDraft.setQuestion(question);
        existingDraft.setUserAnswer("{\"selected\":\"A\"}");
        existingDraft.setIsCorrect(true);
        existingDraft.setIsFlagged(false);

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L))
                .thenReturn(List.of(link1));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L))
                .thenReturn(List.of(existingDraft));

        SaveDiagnosticDraftRequest.DraftAnswerItem item = new SaveDiagnosticDraftRequest.DraftAnswerItem();
        item.setQuestionId(1L);
        item.setSelectedOption("");
        item.setIsFlagged(true);

        SaveDiagnosticDraftRequest req = new SaveDiagnosticDraftRequest();
        req.setAttemptId(200L);
        req.setAnswers(List.of(item));

        service.saveDraftAnswers(1L, req);

        verify(diagnosticAnswerRepo).saveAll(draftAnswersCaptor.capture());
        DiagnosticAnswer saved = draftAnswersCaptor.getValue().get(0);
        assertThat(saved.getId()).isEqualTo(89L);
        assertThat(saved.getUserAnswer()).isNull();
        assertThat(saved.getIsCorrect()).isFalse();
        assertThat(saved.getIsFlagged()).isTrue();
    }

    @Test
    void saveDraftAnswers_wrongUser_throwsForbidden() {
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));

        SaveDiagnosticDraftRequest req = new SaveDiagnosticDraftRequest();
        req.setAttemptId(200L);
        req.setAnswers(Collections.emptyList());

        assertThatThrownBy(() -> service.saveDraftAnswers(999L, req))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(diagnosticAnswerRepo, never()).saveAll(anyList());
    }

    @Test
    void saveDraftAnswers_alreadySubmitted_throwsDiagnosticAlreadySubmitted() {
        attempt.setStatus(EAttemptStatus.SUBMITTED);
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));

        SaveDiagnosticDraftRequest req = new SaveDiagnosticDraftRequest();
        req.setAttemptId(200L);
        req.setAnswers(Collections.emptyList());

        assertThatThrownBy(() -> service.saveDraftAnswers(1L, req))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_ALREADY_SUBMITTED);
        verify(diagnosticAnswerRepo, never()).saveAll(anyList());
    }

    @Test
    void syncRemainingTime_clampsNeverToExceedStoredSecondsAndBlocksWrongUser() {
        attempt.setRemainingSeconds(2000);
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticAttemptRepo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // Client cố gửi số giây lớn hơn (3500 > 2000) -> server giữ nguyên 2000
        SyncDiagnosticTimerRequest cheatReq = new SyncDiagnosticTimerRequest();
        cheatReq.setAttemptId(200L);
        cheatReq.setRemainingSeconds(3500);
        assertThat(service.syncRemainingTime(1L, cheatReq)).isEqualTo(2000L);

        // Client gửi số giây giảm hợp lệ (1850 <= 2000) -> cập nhật 1850
        SyncDiagnosticTimerRequest validReq = new SyncDiagnosticTimerRequest();
        validReq.setAttemptId(200L);
        validReq.setRemainingSeconds(1850);
        assertThat(service.syncRemainingTime(1L, validReq)).isEqualTo(1850L);

        // User khác gọi vào attempt của user 1 -> chặn FORBIDDEN (anti-IDOR)
        assertThatThrownBy(() -> service.syncRemainingTime(999L, validReq))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // =========================================================================
    // TEST submitDiagnostic
    // =========================================================================

    @Test
    void submitDiagnostic_matchesAdminKeyFormatAndSavesIsFlagged() {
        // Admin UI lưu {"key":"A"}, FE gửi {"selected":"A"} kèm isFlagged=true
        question.setCorrectAnswer("{\"key\":\"A\"}");
        setupSubmitMocksWithThreshold("{\"selected\":\"A\"}", 80.0f, null, null);

        SubmitDiagnosticRequest.AnswerItem item = buildAnswerItem(1L, "{\"selected\":\"A\"}");
        item.setIsFlagged(true);
        SubmitDiagnosticRequest req = buildSubmitRequestWithItems(List.of(item));

        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        assertThat(resp.getTotalCorrect()).isEqualTo(1);
        assertThat(attempt.getAnswers()).hasSize(1);
        assertThat(attempt.getAnswers().get(0).getIsCorrect()).isTrue();
        assertThat(attempt.getAnswers().get(0).getIsFlagged()).isTrue();
    }

    @Test
    void submitDiagnostic_forbiddenIfWrongUser() {
        attempt.getUser().setId(999L); // khác userId=1
        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));

        SubmitDiagnosticRequest req = buildSubmitRequest("{\"selected\":\"A\"}");

        assertThatThrownBy(() -> service.submitDiagnostic(1L, req))
                .isInstanceOf(BaseException.class);
    }

    @Test
    void submitDiagnostic_alreadySubmitted_throwsBadRequest() {
        attempt.setStatus(EAttemptStatus.SUBMITTED);
        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));

        SubmitDiagnosticRequest req = buildSubmitRequest("{\"selected\":\"A\"}");

        assertThatThrownBy(() -> service.submitDiagnostic(1L, req))
                .isInstanceOf(BaseException.class);
    }

    @Test
    void submitDiagnostic_partDirective_PASS_noUserAbilitySaved() {
        // Score 100% → passScore=80 → 100 >= 80 → PASS directive → Tầng 2 bị bỏ qua
        setupSubmitMocksWithThreshold("{\"selected\":\"A\"}", 80.0f, null, null);

        SubmitDiagnosticRequest req = buildSubmitRequest("{\"selected\":\"A\"}");
        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        assertThat(resp.getTotalCorrect()).isEqualTo(1);
        assertThat(resp.getTotalQuestions()).isEqualTo(1);
        assertThat(resp.getPartResults()).hasSize(1);
        assertThat(resp.getPartResults().get(0).getDirective()).isEqualTo("PASS");
        verify(userAbilityRepo).findByUserIdWithDetails(1L);
        verify(userAbilityRepo, never()).saveAll(anyList());
    }

    @Test
    void submitDiagnostic_partDirective_ABILITY_DIAGNOSTIC_savesUserAbilityWEAK() {
        setupSubmitMocksWithThreshold("{\"selected\":\"B\"}", 80.0f, 60.0f, null);

        AbilityEvaluationRule rule = new AbilityEvaluationRule();
        rule.setStableThreshold(75.0f);
        rule.setDevelopingThreshold(50.0f);
        rule.setMinEvidenceCount(1);
        rule.setAbility(ability1);
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(List.of(rule));
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);

        SubmitDiagnosticRequest req = buildSubmitRequest("{\"selected\":\"B\"}");
        service.submitDiagnostic(1L, req);

        verify(userAbilityRepo).saveAll(userAbilitiesCaptor.capture());
        List<UserAbility> saved = userAbilitiesCaptor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getStatus()).isEqualTo(EAbilityStatus.WEAK);
    }

    @Test
    void submitDiagnostic_unansweredQuestionsInPart_dividesByTotalPartQuestions() {
        Question q2 = createQuestion(2L, part1, ability1, "{\"selected\":\"B\"}");
        Question q3 = createQuestion(3L, part1, ability1, "{\"selected\":\"C\"}");
        Question q4 = createQuestion(4L, part1, ability1, "{\"selected\":\"D\"}");

        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question, q2, q3, q4));

        TargetPartThreshold threshold = buildThreshold(part1, 80.0f, 60.0f, 35.0f);
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong())).thenReturn(List.of(threshold));

        AbilityEvaluationRule rule = new AbilityEvaluationRule();
        rule.setStableThreshold(75.0f);
        rule.setDevelopingThreshold(50.0f);
        rule.setMinEvidenceCount(1);
        rule.setAbility(ability1);
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(List.of(rule));
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        SubmitDiagnosticRequest req = buildSubmitRequestWithItems(List.of(
                buildAnswerItem(1L, "{\"selected\":\"A\"}"),
                buildAnswerItem(2L, "{\"selected\":\"B\"}")
        ));

        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        assertThat(resp.getTotalCorrect()).isEqualTo(2);
        assertThat(resp.getTotalQuestions()).isEqualTo(4);
        assertThat(resp.getLearningPathId()).isNull();
        assertThat(resp.getPartResults()).hasSize(1);
        assertThat(resp.getPartResults().get(0).getScore()).isEqualTo(50.0f);
        assertThat(resp.getPartResults().get(0).getDirective()).isEqualTo("ABILITY_DIAGNOSTIC");

        verify(userAbilityRepo).saveAll(userAbilitiesCaptor.capture());
        UserAbility ua = userAbilitiesCaptor.getValue().get(0);
        assertThat(ua.getAccuracyRate()).isEqualTo(50.0f);
        assertThat(ua.getEvidenceCount()).isEqualTo(4);
        assertThat(ua.getStatus()).isEqualTo(EAbilityStatus.WEAK);
    }

    @Test
    void submitDiagnostic_unansweredEntirePart_createsFullPartResult() {
        Part part2 = new Part();
        part2.setId(2L);
        part2.setName("Part 2 - Question-Response");
        Question qPart2 = createQuestion(2L, part2, ability1, "{\"selected\":\"B\"}");

        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question, qPart2));

        TargetPartThreshold t1 = buildThreshold(part1, 80.0f, 60.0f, 35.0f);
        TargetPartThreshold t2 = buildThreshold(part2, 80.0f, 60.0f, 35.0f);
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong())).thenReturn(List.of(t1, t2));
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(Collections.emptyList());
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
        when(partRepo.getReferenceById(2L)).thenReturn(part2);
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        SubmitDiagnosticRequest req = buildSubmitRequest("{\"selected\":\"A\"}");
        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        assertThat(resp.getTotalCorrect()).isEqualTo(1);
        assertThat(resp.getTotalQuestions()).isEqualTo(2);
        assertThat(resp.getPartResults()).hasSize(2);

        PartResultResponse part2Result = resp.getPartResults().stream()
                .filter(pr -> pr.getPartId().equals(2L))
                .findFirst()
                .orElseThrow();
        assertThat(part2Result.getScore()).isEqualTo(0.0f);
        assertThat(part2Result.getDirective()).isEqualTo("FULL_PART");
    }

    @Test
    void submitDiagnostic_duplicateQuestionIds_ignoresDuplicates() {
        Question q2 = createQuestion(2L, part1, ability1, "{\"selected\":\"B\"}");

        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question, q2));

        TargetPartThreshold threshold = buildThreshold(part1, 80.0f, 60.0f, 35.0f);
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong())).thenReturn(List.of(threshold));
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(Collections.emptyList());
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        SubmitDiagnosticRequest req = buildSubmitRequestWithItems(List.of(
                buildAnswerItem(1L, "{\"selected\":\"A\"}"),
                buildAnswerItem(1L, "{\"selected\":\"A\"}")
        ));

        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        assertThat(resp.getTotalCorrect()).isEqualTo(1);
        assertThat(resp.getTotalQuestions()).isEqualTo(2);
        assertThat(resp.getPartResults().get(0).getScore()).isEqualTo(50.0f);
        assertThat(resp.getPartResults().get(0).getDirective()).isEqualTo("ABILITY_DIAGNOSTIC");
    }

    @Test
    void submitDiagnostic_upsertsExistingDraftWithoutDuplicateAndPreservesMissingDbDrafts() {
        Question q2 = createQuestion(2L, part1, ability1, "{\"key\":\"B\"}");

        // DB đã lưu nháp trước đó cho cả câu 1 (chọn sai B, có flag) và câu 2 (chọn đúng B)
        DiagnosticAnswer draftQ1 = new DiagnosticAnswer();
        draftQ1.setId(701L);
        draftQ1.setDiagnosticAttempt(attempt);
        draftQ1.setQuestion(question);
        draftQ1.setUserAnswer("{\"selected\":\"B\"}");
        draftQ1.setIsCorrect(false);
        draftQ1.setIsFlagged(true);

        DiagnosticAnswer draftQ2 = new DiagnosticAnswer();
        draftQ2.setId(702L);
        draftQ2.setDiagnosticAttempt(attempt);
        draftQ2.setQuestion(q2);
        draftQ2.setUserAnswer("{\"selected\":\"B\"}");
        draftQ2.setIsCorrect(true);
        draftQ2.setIsFlagged(false);

        // Giả lập Hibernate đã nạp draftQ1 trong collection attempt.getAnswers(), còn draftQ2 chỉ có trong DB query
        attempt.getAnswers().add(draftQ1);

        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question, q2));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L))
                .thenReturn(List.of(draftQ1, draftQ2));

        TargetPartThreshold threshold = buildThreshold(part1, 80.0f, 60.0f, 35.0f);
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong())).thenReturn(List.of(threshold));
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        // Client submit chỉ gửi câu 1 (đổi từ B -> A, bỏ flag), gửi thiếu câu 2
        SubmitDiagnosticRequest.AnswerItem submittedQ1 = buildAnswerItem(1L, "{\"selected\":\"A\"}");
        submittedQ1.setIsFlagged(false);
        SubmitDiagnosticRequest req = buildSubmitRequestWithItems(List.of(submittedQ1));

        DiagnosticResultResponse resp = service.submitDiagnostic(1L, req);

        // Cả 2 câu đều đúng (câu 1 cập nhật lên A, câu 2 giữ lại nháp DB là B)
        assertThat(resp.getTotalCorrect()).isEqualTo(2);
        assertThat(resp.getTotalQuestions()).isEqualTo(2);
        assertThat(resp.getPartResults().get(0).getScore()).isEqualTo(100.0f);
        assertThat(resp.getPartResults().get(0).getDirective()).isEqualTo("PASS");

        // Không add trùng câu 1 vào attempt.getAnswers(), đồng thời bổ sung đủ câu 2 cho AdaptivePathGeneratorService
        assertThat(attempt.getAnswers()).hasSize(2);
        assertThat(draftQ1.getId()).isEqualTo(701L);
        assertThat(draftQ1.getUserAnswer()).isEqualTo("{\"selected\":\"A\"}");
        assertThat(draftQ1.getIsCorrect()).isTrue();
        assertThat(draftQ1.getIsFlagged()).isFalse();
        assertThat(attempt.getAnswers()).containsExactlyInAnyOrder(draftQ1, draftQ2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void submitDiagnostic_retakeSyncsExistingUserAbilitiesInPlaceAndFlushesObsoleteBeforeSave() {
        Question q2 = createQuestion(2L, part1, ability1, "{\"selected\":\"B\"}");

        Part oldPart2 = new Part();
        oldPart2.setId(2L);
        oldPart2.setName("Part 2: Question-Response");

        Ability oldAbility2 = new Ability();
        oldAbility2.setId(20L);
        oldAbility2.setName("Wh-Questions");
        oldAbility2.setPart(oldPart2);

        UserAbility matchingExisting = new UserAbility();
        matchingExisting.setId(901L);
        matchingExisting.setUser(attempt.getUser());
        matchingExisting.setPart(part1);
        matchingExisting.setAbility(ability1);
        matchingExisting.setStatus(EAbilityStatus.WEAK);
        matchingExisting.setAccuracyRate(10.0f);
        matchingExisting.setEvidenceCount(1);

        UserAbility obsoleteExisting = new UserAbility();
        obsoleteExisting.setId(902L);
        obsoleteExisting.setUser(attempt.getUser());
        obsoleteExisting.setPart(oldPart2);
        obsoleteExisting.setAbility(oldAbility2);
        obsoleteExisting.setStatus(EAbilityStatus.WEAK);

        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question, q2));
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong()))
                .thenReturn(List.of(buildThreshold(part1, 80.0f, 60.0f, 35.0f)));
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(Collections.emptyList());
        when(userAbilityRepo.findByUserIdWithDetails(1L))
                .thenReturn(List.of(matchingExisting, obsoleteExisting));
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);

        SubmitDiagnosticRequest req = buildSubmitRequestWithItems(List.of(
                buildAnswerItem(1L, "{\"selected\":\"A\"}"),
                buildAnswerItem(2L, "{\"selected\":\"C\"}")
        ));

        service.submitDiagnostic(1L, req);

        ArgumentCaptor<List<UserAbility>> deleteCaptor = ArgumentCaptor.forClass(List.class);
        verify(userAbilityRepo).deleteAll(deleteCaptor.capture());
        assertThat(deleteCaptor.getValue()).containsExactly(obsoleteExisting);
        verify(userAbilityRepo).flush();

        ArgumentCaptor<List<UserAbility>> saveCaptor = ArgumentCaptor.forClass(List.class);
        verify(userAbilityRepo).saveAll(saveCaptor.capture());
        assertThat(saveCaptor.getValue()).hasSize(1);
        assertThat(saveCaptor.getValue().get(0)).isSameAs(matchingExisting);
        assertThat(matchingExisting.getAccuracyRate()).isEqualTo(50.0f);
        assertThat(matchingExisting.getEvidenceCount()).isEqualTo(2);
    }

    // =========================================================================
    // TEST getResultDetail & getLatestResultDetail (UC07)
    // =========================================================================

    @Test
    void getResultDetail_notSubmitted_throwsDiagnosticNotCompleted() {
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.getResultDetail(1L, 200L))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_NOT_COMPLETED);
    }

    @Test
    void getLatestResultDetail_success_returnsMappedReport() {
        attempt.setStatus(EAttemptStatus.SUBMITTED);
        attempt.setCompletedAt(LocalDateTime.now());

        Part part5 = new Part();
        part5.setId(5L);
        part5.setName("Part 5: Incomplete Sentences");

        Question readingQuestion = new Question();
        readingQuestion.setId(2L);
        readingQuestion.setPart(part5);

        DiagnosticTestQuestion link1 = new DiagnosticTestQuestion();
        link1.setOrderNo(1);
        link1.setQuestion(question);

        DiagnosticTestQuestion link2 = new DiagnosticTestQuestion();
        link2.setOrderNo(2);
        link2.setQuestion(readingQuestion);

        DiagnosticAnswer ans1 = new DiagnosticAnswer();
        ans1.setQuestion(question);
        ans1.setIsCorrect(true);

        DiagnosticAnswer ans2 = new DiagnosticAnswer();
        ans2.setQuestion(readingQuestion);
        ans2.setIsCorrect(true);

        PartDiagnosticResult pr1 = new PartDiagnosticResult();
        pr1.setPart(part1);
        pr1.setScore(100.0f);
        pr1.setDirective(EPartDirective.PASS);

        PartDiagnosticResult pr5 = new PartDiagnosticResult();
        pr5.setPart(part5);
        pr5.setScore(100.0f);
        pr5.setDirective(EPartDirective.PASS);

        when(diagnosticAttemptRepo.findTopByUserIdAndDiagnosticTestTestTypeAndStatusOrderByCompletedAtDesc(
                1L, ETestType.DIAGNOSTIC, EAttemptStatus.SUBMITTED))
                .thenReturn(Optional.of(attempt));
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(partDiagnosticResultRepo.findByDiagnosticAttemptIdWithPart(200L)).thenReturn(List.of(pr1, pr5));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L)).thenReturn(List.of(ans1, ans2));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L)).thenReturn(List.of(link1, link2));
        when(questionRepo.findAllWithAbilitiesByIdIn(List.of(1L, 2L))).thenReturn(List.of(question, readingQuestion));
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(Collections.emptyList());
        when(toeicScoreConversionRepo.findAll()).thenReturn(Collections.emptyList());
        when(learningPathRepo.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(Collections.emptyList());

        DiagnosticResultDetailResponse detail = service.getLatestResultDetail(1L);

        assertThat(detail.getAttemptId()).isEqualTo(200L);
        assertThat(detail.getPredictedScore()).isEqualTo(990);
        assertThat(detail.getTargetScore()).isEqualTo(650);
    }

    @Test
    void getReviewData_notOwner_throwsForbidden() {
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.getReviewData(999L, 200L))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void getReviewData_inProgressAttempt_throwsDiagnosticNotCompleted() {
        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> service.getReviewData(1L, 200L))
                .isInstanceOf(BaseException.class)
                .extracting(e -> ((BaseException) e).getErrorCode())
                .isEqualTo(ErrorCode.DIAGNOSTIC_NOT_COMPLETED);
    }

    @Test
    void getReviewData_submittedAttempt_returnsQuestionsWithAnswersAndExplanation() {
        attempt.setStatus(EAttemptStatus.SUBMITTED);
        attempt.setCompletedAt(LocalDateTime.now());
        question.setQuestionData("{\"text\":\"Question 1\",\"options\":[{\"key\":\"A\",\"text\":\"Opt A\"},{\"key\":\"B\",\"text\":\"Opt B\"}]}");
        question.setExplanation("{\"clue\":\"Clue text\",\"analysis\":\"Analysis text\"}");

        DiagnosticTestQuestion link = new DiagnosticTestQuestion();
        link.setOrderNo(1);
        link.setQuestion(question);

        DiagnosticAnswer ans = new DiagnosticAnswer();
        ans.setQuestion(question);
        ans.setUserAnswer("{\"selected\":\"B\"}");
        ans.setIsCorrect(false);
        ans.setIsFlagged(true);

        when(diagnosticAttemptRepo.findByIdWithContext(200L)).thenReturn(Optional.of(attempt));
        when(diagnosticTestQuestionRepo.findAllByDiagnosticTestIdOrderByOrderNoAsc(100L)).thenReturn(List.of(link));
        when(questionRepo.findAllWithMediasAndParentByIdIn(List.of(1L))).thenReturn(List.of(question));
        when(diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(200L)).thenReturn(List.of(ans));

        DiagnosticReviewResponse review = service.getReviewData(1L, 200L);

        assertThat(review.getAttemptId()).isEqualTo(200L);
        assertThat(review.getTotalQuestions()).isEqualTo(1);
        assertThat(review.getCorrectCount()).isEqualTo(0);
        assertThat(review.getQuestions()).hasSize(1);
        assertThat(review.getQuestions().get(0).getUserAnswer()).isEqualTo("B");
        assertThat(review.getQuestions().get(0).getCorrectAnswer()).isEqualTo("A");
        assertThat(review.getQuestions().get(0).getIsCorrect()).isFalse();
        assertThat(review.getQuestions().get(0).getIsFlagged()).isTrue();
        assertThat(review.getQuestions().get(0).getExplanation().getClue()).isEqualTo("Clue text");
        assertThat(attempt.getHasViewedReview()).isTrue();
        assertThat(attempt.getReviewViewedAt()).isNotNull();
        verify(diagnosticAttemptRepo).save(attempt);
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private void setupSubmitMocksWithThreshold(String userAnswer, Float passScore, Float confirmingScore, Float fullPartThreshold) {
        when(diagnosticAttemptRepo.findById(200L)).thenReturn(Optional.of(attempt));
        when(questionRepo.findAllWithAbilitiesByIdIn(anyList())).thenReturn(List.of(question));

        TargetPartThreshold threshold = buildThreshold(part1, passScore, confirmingScore, fullPartThreshold);
        when(targetPartThresholdRepo.findByTargetProfileId(anyLong())).thenReturn(List.of(threshold));

        when(diagnosticAttemptRepo.save(any())).thenReturn(attempt);
        when(abilityRuleRepo.findAllWithDetails()).thenReturn(Collections.emptyList());
        when(userAbilityRepo.findByUserIdWithDetails(1L)).thenReturn(Collections.emptyList());
        when(partRepo.getReferenceById(1L)).thenReturn(part1);
    }

    private TargetPartThreshold buildThreshold(Part part, Float passScore, Float confirmingScore, Float fullPartThreshold) {
        TargetPartThreshold threshold = new TargetPartThreshold();
        threshold.setPart(part);
        threshold.setPassScore(passScore);
        threshold.setConfirmingScore(confirmingScore);
        threshold.setFullPartThreshold(fullPartThreshold);
        return threshold;
    }

    private Question createQuestion(Long id, Part part, Ability ability, String correctAnswer) {
        QuestionAbility qa = new QuestionAbility();
        qa.setAbility(ability);
        Question q = new Question();
        q.setId(id);
        q.setPart(part);
        q.setCorrectAnswer(correctAnswer);
        q.setQuestionAbilities(List.of(qa));
        return q;
    }

    private SubmitDiagnosticRequest.AnswerItem buildAnswerItem(Long questionId, String userAnswer) {
        SubmitDiagnosticRequest.AnswerItem item = new SubmitDiagnosticRequest.AnswerItem();
        item.setQuestionId(questionId);
        item.setUserAnswer(userAnswer);
        return item;
    }

    private SubmitDiagnosticRequest buildSubmitRequestWithItems(List<SubmitDiagnosticRequest.AnswerItem> items) {
        SubmitDiagnosticRequest req = new SubmitDiagnosticRequest();
        req.setAttemptId(200L);
        req.setTargetProfileId(5L);
        req.setAnswers(items);
        req.setDurationSeconds(1800);
        return req;
    }

    private SubmitDiagnosticRequest buildSubmitRequest(String userAnswer) {
        return buildSubmitRequestWithItems(List.of(buildAnswerItem(1L, userAnswer)));
    }
}
