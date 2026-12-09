package com.example.be.service.examination.implement;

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
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.DiagnosticTestQuestion;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.setting.TargetPartThreshold;
import com.example.be.entity.setting.ToeicScoreConversion;
import com.example.be.entity.user.TargetProfile;
import com.example.be.entity.user.User;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.diagnostic.EAttemptStatus;
import com.example.be.enums.diagnostic.EExamStatus;
import com.example.be.enums.diagnostic.EPartDirective;
import com.example.be.enums.diagnostic.ETestType;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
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
import com.example.be.service.examination.service.DiagnosticReportAnalysisService;
import com.example.be.service.examination.service.DiagnosticScoringService;
import com.example.be.service.examination.util.ExamAnswerJsonFormatter;
import com.example.be.service.examination.util.ToeicScoreCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Phòng thi chẩn đoán (UC06), Bộ máy chấm điểm 2 tầng
 * và Báo cáo chẩn đoán kèm Biểu đồ Radar năng lực (UC07).
 *
 * <p>Luồng chính:
 * <pre>
 * Mở phòng thi (resume / start) → Tải câu hỏi (DiagnosticRoomMapper)
 *   → Nộp bài (submit) → Tính điểm % từng Part (Tầng 1)
 *   → Phân nhánh PASS / CONFIRM / ABILITY_DIAGNOSTIC / FULL_PART theo TargetPartThreshold
 *   → Với CONFIRM & ABILITY_DIAGNOSTIC: tính accuracyRate từng Ability (Tầng 2)
 *   → Lưu UserAbility → Trả báo cáo chi tiết (DiagnosticResultMapper)
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosticScoringServiceImpl implements DiagnosticScoringService {

    // Số câu tối thiểu để kết quả Ability đủ độ tin cậy
    private static final int MIN_EVIDENCE_COUNT_FALLBACK = 1;
    // Ngưỡng cắt fallback khi DB chưa cấu hình AbilityEvaluationRule
    private static final float DEFAULT_CONFIRM_CUTOFF = 50.0f;
    private static final float DEFAULT_WEAK_CUTOFF = 75.0f;
    private static final int DEFAULT_DURATION_MINUTES = 45;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final List<EAttemptStatus> COMPLETED_DIAGNOSTIC_STATUSES = List.of(
            EAttemptStatus.SUBMITTED,
            EAttemptStatus.TIMED_OUT
    );

    private final DiagnosticTestRepository diagnosticTestRepo;
    private final DiagnosticAttemptRepository diagnosticAttemptRepo;
    private final DiagnosticTestQuestionRepository diagnosticTestQuestionRepo;
    private final PartDiagnosticResultRepository partDiagnosticResultRepo;
    private final DiagnosticAnswerRepository diagnosticAnswerRepo;
    private final QuestionRepository questionRepo;
    private final TargetPartThresholdRepository targetPartThresholdRepo;
    private final AbilityEvaluationRuleRepository abilityRuleRepo;
    private final ToeicScoreConversionRepository toeicScoreConversionRepo;
    private final UserAbilityRepository userAbilityRepo;
    private final UserRepository userRepo;
    private final TargetProfileRepository targetProfileRepo;
    private final PartRepository partRepo;
    private final LearningPathRepository learningPathRepo;
    private final DiagnosticRoomMapper diagnosticRoomMapper;
    private final DiagnosticReportAnalysisService diagnosticReportAnalysisService;
    private final DiagnosticReviewMapper diagnosticReviewMapper;
    private final ExamQuestionMapper examQuestionMapper;
    private final AdaptivePathGeneratorService adaptivePathGeneratorService;

    // =========================================================================
    // PUBLIC API
    // =========================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public StartDiagnosticResponse startDiagnostic(Long userId, StartDiagnosticRequest request) {
        // Bước 1: Kiểm tra tồn tại học viên và xác định mục tiêu AIM gắn với lượt thi
        User user = userRepo.findWithTargetProfileById(userId)
                .or(() -> userRepo.findById(userId))
                .orElseThrow(() -> new BaseException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng"));

        TargetProfile targetProfile = resolveTargetProfile(user, request != null ? request.getTargetProfileId() : null);
        if (request != null && request.getDiagnosticTestId() == null && targetProfile == null) {
            throw new BaseException(ErrorCode.BAD_REQUEST, "Vui lòng thiết lập mục tiêu điểm TOEIC (AIM) trước khi làm bài thi chẩn đoán");
        }
        Long targetProfileId = targetProfile != null ? targetProfile.getId() : null;

        // Bước 2: Tìm đề thi theo ID chỉ định hoặc đề DIAGNOSTIC đang ACTIVE trong hệ thống (Ngoại lệ 2a)
        DiagnosticTest test = resolveDiagnosticTest(request != null ? request.getDiagnosticTestId() : null);

        // QUY TẮC NGHIỆP VỤ: Hệ thống tách biệt đề DIAGNOSTIC (chẩn đoán đầu vào) và FULL_MOCK_TEST (thi thử đầu ra).
        if (test.getTestType() != ETestType.DIAGNOSTIC) {
            throw new BaseException(ErrorCode.BAD_REQUEST, "Chỉ đề thi loại DIAGNOSTIC mới dùng được cho chẩn đoán năng lực");
        }
        if (test.getExamStatus() != EExamStatus.ACTIVE) {
            throw new BaseException(ErrorCode.EXAM_NOT_ACTIVE);
        }

        boolean isForceRetake = request != null && Boolean.TRUE.equals(request.getForceRetake());

        // Bước 3: Kiểm tra quy tắc khóa làm lại bài chẩn đoán ở phạm vi toàn tài khoản (chỉ tính đề DIAGNOSTIC, không tính FULL_MOCK_TEST):
        // - Nếu chủ động làm lại (forceRetake = true) nhưng đã từng mở xem đáp án Review -> khóa vĩnh viễn.
        // - Nếu không forceRetake -> đã hoàn thành chẩn đoán trước đó (kể cả khi vừa đổi AIM hay đổi đề) thì chặn thi lại.
        if (isForceRetake) {
            if (diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndHasViewedReviewTrue(userId, ETestType.DIAGNOSTIC)) {
                throw new BaseException(ErrorCode.DIAGNOSTIC_RETAKE_LOCKED_AFTER_REVIEW);
            }
        } else if (diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndStatusIn(
                userId,
                ETestType.DIAGNOSTIC,
                COMPLETED_DIAGNOSTIC_STATUSES
        )) {
            throw new BaseException(ErrorCode.DIAGNOSTIC_ALREADY_COMPLETED);
        }

        // Bước 4: Xử lý phiên làm bài IN_PROGRESS hiện có (khôi phục nếu đang làm tiếp, hoặc đóng phiên cũ nếu chủ động làm lại)
        Optional<DiagnosticAttempt> inProgressOpt = findExistingInProgressAttempt(userId, test.getId(), targetProfileId);
        if (inProgressOpt.isPresent()) {
            DiagnosticAttempt existing = inProgressOpt.get();
            if (!isForceRetake) {
                return diagnosticRoomMapper.toStartResponse(existing, test, targetProfileId);
            }
            // Đánh dấu lượt dang dở cũ thành ABANDONED trước khi tạo lượt làm lại mới
            existing.setStatus(EAttemptStatus.ABANDONED);
            diagnosticAttemptRepo.save(existing);
        }

        // Bước 5: Khởi tạo bản ghi DiagnosticAttempt mới ở trạng thái IN_PROGRESS kèm bộ đếm giây ban đầu
        int initialDurationSeconds = resolveTotalDurationSeconds(test);
        DiagnosticAttempt attempt = new DiagnosticAttempt();
        attempt.setUser(user);
        attempt.setDiagnosticTest(test);
        attempt.setTargetProfile(targetProfile);
        attempt.setStatus(EAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setRemainingSeconds(initialDurationSeconds);
        attempt = diagnosticAttemptRepo.save(attempt);

        log.info("Khởi tạo lượt thi chẩn đoán attemptId={} cho userId={}, targetProfileId={}, forceRetake={}",
                attempt.getId(), userId, targetProfileId, isForceRetake);

        return diagnosticRoomMapper.toStartResponse(attempt, test, targetProfileId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public DiagnosticRoomResponse getExamForAttempt(Long userId, Long attemptId) {
        // Bước 1: Nạp lượt thi và kiểm tra quyền sở hữu (chống IDOR) + trạng thái IN_PROGRESS
        DiagnosticAttempt attempt = loadOwnedInProgressAttempt(
                userId,
                attemptId,
                "Bạn không có quyền truy cập lượt thi này"
        );

        return buildDiagnosticRoomResponse(attempt);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void saveDraftAnswers(Long userId, SaveDiagnosticDraftRequest request) {
        // Bước 1: Tải lượt thi, kiểm tra quyền sở hữu (chống IDOR), đúng loại đề DIAGNOSTIC và đang ở trạng thái IN_PROGRESS
        DiagnosticAttempt attempt = loadOwnedInProgressAttempt(
                userId,
                request.getAttemptId(),
                "Bạn không có quyền lưu nháp cho lượt thi này"
        );
        if (request.getAnswers() == null || request.getAnswers().isEmpty()) {
            return;
        }

        // Bước 2: Lập bảng tra cứu câu hỏi hợp lệ thuộc đề thi hiện tại (bỏ qua questionId ngoài đề)
        List<DiagnosticTestQuestion> orderedQuestions = loadOrderedTestQuestions(attempt.getDiagnosticTest());
        Map<Long, Question> questionMap = orderedQuestions.stream()
                .map(DiagnosticTestQuestion::getQuestion)
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));

        // Bước 3: Nạp sẵn các bản ghi nháp đã lưu trong DB theo questionId để cập nhật tại chỗ (tránh lỗi trùng uk_diagnostic_answer)
        Map<Long, DiagnosticAnswer> existingByQuestionId = indexAttemptAnswersByQuestionId(attempt.getId());

        // Bước 4: Gom nhóm cập nhật theo questionId (dùng LinkedHashMap để tránh tạo 2 entity mới nếu client gửi trùng câu trong batch)
        Map<Long, DiagnosticAnswer> stagedByQuestionId = new LinkedHashMap<>();
        for (SaveDiagnosticDraftRequest.DraftAnswerItem item : request.getAnswers()) {
            if (item == null || item.getQuestionId() == null) {
                continue;
            }
            Question question = questionMap.get(item.getQuestionId());
            if (question == null) {
                continue;
            }

            String normalizedOption = examQuestionMapper.normalizeOptionKey(item.getSelectedOption());
            String correctKey = examQuestionMapper.extractAnswerKey(question.getCorrectAnswer());
            boolean isCorrect = normalizedOption != null && normalizedOption.equalsIgnoreCase(correctKey);

            DiagnosticAnswer answer = stagedByQuestionId.get(question.getId());
            if (answer == null) {
                answer = existingByQuestionId.getOrDefault(question.getId(), new DiagnosticAnswer());
            }
            answer.setDiagnosticAttempt(attempt);
            answer.setQuestion(question);
            answer.setUserAnswer(ExamAnswerJsonFormatter.toSelectedAnswerJson(normalizedOption));
            answer.setIsCorrect(isCorrect);
            answer.setIsFlagged(Boolean.TRUE.equals(item.getIsFlagged()));
            stagedByQuestionId.put(question.getId(), answer);
        }

        if (!stagedByQuestionId.isEmpty()) {
            diagnosticAnswerRepo.saveAll(new ArrayList<>(stagedByQuestionId.values()));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public DiagnosticRoomResponse getActiveSession(Long userId) {
        // Bước 1: Tìm phiên làm bài chẩn đoán (DIAGNOSTIC) đang diễn ra (IN_PROGRESS) gần nhất của học viên
        Optional<DiagnosticAttempt> activeOpt = diagnosticAttemptRepo
                .findTopByUserIdAndDiagnosticTestTestTypeAndStatusOrderByStartedAtDesc(
                        userId,
                        ETestType.DIAGNOSTIC,
                        EAttemptStatus.IN_PROGRESS
                );
        if (activeOpt.isEmpty()) {
            return null;
        }

        DiagnosticAttempt attempt = activeOpt.get();
        User user = userRepo.findWithTargetProfileById(userId).orElse(attempt.getUser());

        // Bước 2: Nếu học viên vừa đổi sang một mốc AIM khác với phiên IN_PROGRESS cũ, đóng phiên cũ sang ABANDONED
        Long currentUserTargetId = user != null && user.getTargetProfile() != null ? user.getTargetProfile().getId() : null;
        Long attemptTargetId = attempt.getTargetProfile() != null ? attempt.getTargetProfile().getId() : null;
        if (currentUserTargetId != null && attemptTargetId != null && !Objects.equals(currentUserTargetId, attemptTargetId)) {
            attempt.setStatus(EAttemptStatus.ABANDONED);
            diagnosticAttemptRepo.save(attempt);
            return null;
        }

        return buildDiagnosticRoomResponse(attempt);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public long syncRemainingTime(Long userId, SyncDiagnosticTimerRequest request) {
        // Bước 1: Tải lượt thi, kiểm tra quyền sở hữu (chống IDOR) và bảo đảm lượt thi vẫn đang mở (IN_PROGRESS)
        DiagnosticAttempt attempt = loadOwnedInProgressAttempt(
                userId,
                request.getAttemptId(),
                "Bạn không có quyền cập nhật thời gian lượt thi này"
        );

        // Bước 2: Clamp thời gian còn lại — chỉ cho phép giữ nguyên hoặc giảm dần, ngăn client sửa tăng thời gian
        int totalDurationSeconds = resolveTotalDurationSeconds(attempt.getDiagnosticTest());
        int currentStored = attempt.getRemainingSeconds() != null
                ? Math.min(attempt.getRemainingSeconds(), totalDurationSeconds)
                : totalDurationSeconds;
        int requestedSeconds = Math.max(0, request.getRemainingSeconds());
        int clampedSeconds = Math.min(currentStored, requestedSeconds);

        // Bước 3: Lưu số giây còn lại mới nhất để ngưng đọng đồng hồ nếu học viên tạm dừng hoặc thoát ngang
        attempt.setRemainingSeconds(clampedSeconds);
        diagnosticAttemptRepo.save(attempt);
        return clampedSeconds;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public DiagnosticResultResponse submitDiagnostic(Long userId, SubmitDiagnosticRequest request) {
        // Bước 1: Nạp lượt thi và kiểm tra bảo mật (chống IDOR + chống nộp lại nhiều lần)
        DiagnosticAttempt attempt = diagnosticAttemptRepo.findById(request.getAttemptId())
                .orElseThrow(() -> new BaseException(ErrorCode.DIAGNOSTIC_ATTEMPT_NOT_FOUND));

        // SECURITY: Đối chiếu userId từ JWT với chủ sở hữu attempt để ngăn học viên nộp bài hộ/phá bài người khác
        if (!attempt.getUser().getId().equals(userId)) {
            throw new BaseException(ErrorCode.FORBIDDEN, "Bạn không có quyền nộp bài lượt thi này");
        }

        // Chỉ cho phép nộp bài khi lượt thi thuộc loại DIAGNOSTIC và đang ở trạng thái IN_PROGRESS
        if (attempt.getDiagnosticTest() != null && attempt.getDiagnosticTest().getTestType() != ETestType.DIAGNOSTIC) {
            throw new BaseException(ErrorCode.BAD_REQUEST, "Lượt thi này không thuộc bài thi chẩn đoán");
        }
        if (attempt.getStatus() != EAttemptStatus.IN_PROGRESS) {
            throw new BaseException(ErrorCode.DIAGNOSTIC_ALREADY_SUBMITTED);
        }

        Long targetProfileId = request.getTargetProfileId() != null
                ? request.getTargetProfileId()
                : (attempt.getTargetProfile() != null ? attempt.getTargetProfile().getId() : null);

        TargetProfile resolvedTargetProfile = attempt.getTargetProfile();
        if (targetProfileId != null
                && (resolvedTargetProfile == null || !targetProfileId.equals(resolvedTargetProfile.getId()))) {
            resolvedTargetProfile = targetProfileRepo.findById(targetProfileId)
                    .orElseThrow(() -> new BaseException(
                            ErrorCode.TARGET_NOT_FOUND,
                            "Không tìm thấy TargetProfile với ID: " + targetProfileId
                    ));
            attempt.setTargetProfile(resolvedTargetProfile);
        }

        // Bước 2: Tải trước toàn bộ câu hỏi của đề kèm Part & Ability (1 query JOIN FETCH) rồi upsert và chấm đúng/sai từng đáp án
        DiagnosticTest test = attempt.getDiagnosticTest();
        Map<Long, Question> questionMap = loadQuestionMapWithAbilities(test);
        // buildAndSaveAnswers đã tự cập nhật entity nháp có sẵn và đồng bộ các câu mới vào attempt.getAnswers()
        List<DiagnosticAnswer> answers = buildAndSaveAnswers(attempt, request.getAnswers(), questionMap);

        // Bước 3: Chốt trạng thái bài thi đã nộp và ghi nhận thời lượng làm bài thực tế
        attempt.setStatus(EAttemptStatus.SUBMITTED);
        attempt.setCompletedAt(LocalDateTime.now());
        if (request.getDurationSeconds() != null) {
            attempt.setDurationSeconds(request.getDurationSeconds());
        }

        // Bước 4: Chấm điểm Tầng 1 (Macro) — tính % điểm đúng từng Part trên tổng số câu của đề,
        // đối chiếu TargetPartThreshold (3 mốc → 4 nhánh: PASS / CONFIRM / ABILITY_DIAGNOSTIC / FULL_PART)
        List<PartDiagnosticResult> partResults = scoreAllParts(attempt, targetProfileId, answers, questionMap);
        attempt.getPartResults().addAll(partResults);
        diagnosticAttemptRepo.save(attempt);

        // Bước 5: Chấm điểm Tầng 2 (Micro) — chỉ soi kỹ năng con (Ability) cho các Part rơi vào CONFIRM hoặc ABILITY_DIAGNOSTIC,
        // áp dụng đánh giá nhị phân 2 mốc cắt (developingThreshold 50% vs stableThreshold 75%) và lưu UserAbility
        evaluateAndSaveUserAbilities(attempt, partResults, targetProfileId, answers, questionMap);

        // Bước 6: Đồng bộ mục tiêu AIM của học viên theo lượt thi và kích hoạt sinh lộ trình thích ứng (UC06 → UC09)
        syncUserTargetProfile(attempt.getUser(), resolvedTargetProfile);
        Long generatedLearningPathId = null;
        // Chỉ gọi thuật toán sinh lộ trình khi lượt thi có gắn mục tiêu AIM hợp lệ
        if (targetProfileId != null) {
            LearningPath generatedPath = adaptivePathGeneratorService.generateAdaptivePath(attempt, targetProfileId);
            // Lấy ID lộ trình vừa sinh để FE điều hướng thẳng từ trang Báo cáo chẩn đoán sang Lộ trình học
            generatedLearningPathId = generatedPath != null ? generatedPath.getId() : null;
        }
        log.info("Hoàn tất chấm bài chẩn đoán attemptId={} cho user={}, learningPathId={}",
                attempt.getId(), userId, generatedLearningPathId);

        // Bước 7: Tổng hợp kết quả trả về cho trang Báo cáo chẩn đoán (totalQuestions lấy theo tổng câu của đề, không lấy theo answers.size)
        int totalCorrect = (int) answers.stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();
        List<PartResultResponse> partResultResponses = partResults.stream()
                .map(pr -> PartResultResponse.builder()
                        .partId(pr.getPart().getId())
                        .partName(pr.getPart().getName())
                        .score(pr.getScore())
                        .directive(pr.getDirective().name())
                        .build())
                .collect(Collectors.toList());

        return DiagnosticResultResponse.builder()
                .attemptId(attempt.getId())
                .totalCorrect(totalCorrect)
                .totalQuestions(questionMap.size())
                .partResults(partResultResponses)
                .learningPathId(generatedLearningPathId)
                .build();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public DiagnosticResultDetailResponse getResultDetail(Long userId, Long attemptId) {
        // Bước 1: Nạp lượt thi và kiểm tra quyền sở hữu (chống IDOR) + điều kiện đã nộp bài (UC07 Luồng 1b)
        DiagnosticAttempt attempt = loadCompletedAttemptWithOwnership(
                userId,
                attemptId,
                "Bạn không có quyền xem báo cáo của lượt thi này"
        );

        // Bước 2: Tải các dữ liệu liên quan theo từng query riêng biệt để tránh N+1 và tránh MultipleBagFetchException
        List<PartDiagnosticResult> partResults = partDiagnosticResultRepo.findByDiagnosticAttemptIdWithPart(attemptId);
        List<DiagnosticAnswer> answers = diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(attemptId);

        List<Question> examQuestions = loadOrderedExamQuestionsWithAbilities(attempt.getDiagnosticTest());
        List<UserAbility> userAbilities = userAbilityRepo.findByUserIdWithDetails(userId);
        List<AbilityEvaluationRule> abilityRules = abilityRuleRepo.findAllWithDetails();

        TargetProfile targetProfile = attempt.getTargetProfile() != null
                ? attempt.getTargetProfile()
                : attempt.getUser().getTargetProfile();

        LearningPath learningPath = resolveLearningPathForAttempt(userId, attemptId);
        boolean hasAnyReviewedAttempt = Boolean.TRUE.equals(attempt.getHasViewedReview())
                || diagnosticAttemptRepo.existsByUserIdAndDiagnosticTestTestTypeAndHasViewedReviewTrue(
                        userId,
                        ETestType.DIAGNOSTIC
                );

        // Bước 3: Nạp bảng quy đổi điểm chuẩn ETS (101 mốc cố định) và phân tích kết xuất DTO báo cáo
        Map<Integer, ToeicScoreConversion> conversionMap =
                ToeicScoreCalculator.toConversionMap(toeicScoreConversionRepo.findAll());
        return diagnosticReportAnalysisService.buildDetailReport(
                attempt,
                partResults,
                answers,
                examQuestions,
                userAbilities,
                abilityRules,
                targetProfile,
                learningPath,
                conversionMap,
                hasAnyReviewedAttempt
        );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public DiagnosticResultDetailResponse getLatestResultDetail(Long userId) {
        DiagnosticAttempt latestSubmitted = diagnosticAttemptRepo
                .findTopByUserIdAndDiagnosticTestTestTypeAndStatusOrderByCompletedAtDesc(
                        userId,
                        ETestType.DIAGNOSTIC,
                        EAttemptStatus.SUBMITTED
                )
                .orElseThrow(() -> new BaseException(
                        ErrorCode.DIAGNOSTIC_NOT_COMPLETED,
                        "Bạn chưa có dữ liệu bài thi chẩn đoán. Vui lòng tham gia làm bài kiểm tra đầu vào trước"
                ));
        return getResultDetail(userId, latestSubmitted.getId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public DiagnosticReviewResponse getReviewData(Long userId, Long attemptId) {
        // Bước 1: Nạp lượt thi, kiểm tra quyền sở hữu (chống IDOR) và bảo đảm lượt thi đã hoàn thành
        DiagnosticAttempt attempt = loadCompletedAttemptWithOwnership(
                userId,
                attemptId,
                "Bạn không có quyền xem lại bài thi của lượt thi này"
        );

        // Đánh dấu học viên đã mở xem đáp án chi tiết để khóa quyền làm lại bài thi chẩn đoán sau này
        if (!Boolean.TRUE.equals(attempt.getHasViewedReview())) {
            attempt.setHasViewedReview(true);
            attempt.setReviewViewedAt(LocalDateTime.now());
            diagnosticAttemptRepo.save(attempt);
        }

        // Bước 2: Tải danh sách câu hỏi theo đúng orderNo của đề kèm Media & câu hỏi cha (chống N+1)
        DiagnosticTest test = attempt.getDiagnosticTest();
        List<DiagnosticTestQuestion> orderedQuestions = loadOrderedTestQuestions(test);
        Map<Long, Question> detailedQuestionMap = loadDetailedQuestionsForRoom(orderedQuestions);

        // Bước 3: Tải toàn bộ câu trả lời đã lưu của lượt thi và lập Map theo questionId để tra cứu O(1)
        Map<Long, DiagnosticAnswer> answerByQuestionId = indexAttemptAnswersByQuestionId(attemptId);

        // Bước 4: Ánh xạ sang DTO xem lại thông qua DiagnosticReviewMapper
        return diagnosticReviewMapper.toReviewResponse(
                test,
                attempt,
                orderedQuestions,
                detailedQuestionMap,
                answerByQuestionId
        );
    }

    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    private TargetProfile resolveTargetProfile(User user, Long requestedTargetProfileId) {
        if (requestedTargetProfileId != null) {
            if (user.getTargetProfile() != null && requestedTargetProfileId.equals(user.getTargetProfile().getId())) {
                return user.getTargetProfile();
            }
            TargetProfile profile = targetProfileRepo.findById(requestedTargetProfileId)
                    .orElseThrow(() -> new BaseException(ErrorCode.TARGET_NOT_FOUND));
            if (!Boolean.TRUE.equals(profile.getStatus())) {
                throw new BaseException(ErrorCode.TARGET_PROFILE_INACTIVE);
            }
            return profile;
        }
        return user.getTargetProfile();
    }

    private DiagnosticTest resolveDiagnosticTest(Long requestedTestId) {
        if (requestedTestId != null) {
            return diagnosticTestRepo.findById(requestedTestId)
                    .orElseThrow(() -> new BaseException(ErrorCode.EXAM_NOT_FOUND));
        }
        return diagnosticTestRepo.findFirstByTestTypeAndExamStatus(ETestType.DIAGNOSTIC, EExamStatus.ACTIVE)
                .orElseThrow(() -> new BaseException(ErrorCode.EXAM_NOT_ACTIVE));
    }

    private Optional<DiagnosticAttempt> findExistingInProgressAttempt(Long userId, Long testId, Long targetProfileId) {
        if (targetProfileId != null) {
            return diagnosticAttemptRepo
                    .findTopByUserIdAndDiagnosticTestIdAndTargetProfileIdAndStatusOrderByStartedAtDesc(
                            userId, testId, targetProfileId, EAttemptStatus.IN_PROGRESS
                    );
        }
        return diagnosticAttemptRepo
                .findTopByUserIdAndDiagnosticTestIdAndStatusOrderByStartedAtDesc(
                        userId, testId, EAttemptStatus.IN_PROGRESS
                );
    }

    private DiagnosticAttempt loadOwnedInProgressAttempt(
            Long userId,
            Long attemptId,
            String forbiddenMessage
    ) {
        DiagnosticAttempt attempt = diagnosticAttemptRepo.findByIdWithContext(attemptId)
                .or(() -> diagnosticAttemptRepo.findById(attemptId))
                .orElseThrow(() -> new BaseException(ErrorCode.DIAGNOSTIC_ATTEMPT_NOT_FOUND));

        // SECURITY: Kiểm tra chủ sở hữu lượt thi để ngăn hành vi truy cập/sửa đổi chéo người dùng (IDOR)
        if (!attempt.getUser().getId().equals(userId)) {
            throw new BaseException(ErrorCode.FORBIDDEN, forbiddenMessage);
        }
        if (attempt.getDiagnosticTest() != null && attempt.getDiagnosticTest().getTestType() != ETestType.DIAGNOSTIC) {
            throw new BaseException(ErrorCode.BAD_REQUEST, "Lượt thi này không thuộc bài thi chẩn đoán");
        }
        if (attempt.getStatus() != EAttemptStatus.IN_PROGRESS) {
            throw new BaseException(ErrorCode.DIAGNOSTIC_ALREADY_SUBMITTED);
        }
        return attempt;
    }

    private DiagnosticAttempt loadCompletedAttemptWithOwnership(
            Long userId,
            Long attemptId,
            String forbiddenMessage
    ) {
        DiagnosticAttempt attempt = diagnosticAttemptRepo.findByIdWithContext(attemptId)
                .or(() -> diagnosticAttemptRepo.findById(attemptId))
                .orElseThrow(() -> new BaseException(ErrorCode.DIAGNOSTIC_ATTEMPT_NOT_FOUND));

        if (!attempt.getUser().getId().equals(userId)) {
            throw new BaseException(ErrorCode.FORBIDDEN, forbiddenMessage);
        }
        if (attempt.getDiagnosticTest() != null && attempt.getDiagnosticTest().getTestType() != ETestType.DIAGNOSTIC) {
            throw new BaseException(ErrorCode.BAD_REQUEST, "Lượt thi này không thuộc bài thi chẩn đoán");
        }
        if (attempt.getStatus() != EAttemptStatus.SUBMITTED && attempt.getStatus() != EAttemptStatus.TIMED_OUT) {
            throw new BaseException(
                    ErrorCode.DIAGNOSTIC_NOT_COMPLETED,
                    "Bạn chưa có dữ liệu bài thi chẩn đoán. Vui lòng tham gia làm bài kiểm tra đầu vào trước"
            );
        }
        return attempt;
    }

    private List<DiagnosticTestQuestion> loadOrderedTestQuestions(DiagnosticTest test) {
        if (test == null) {
            return Collections.emptyList();
        }
        List<DiagnosticTestQuestion> orderedQuestions = diagnosticTestQuestionRepo
                .findAllByDiagnosticTestIdOrderByOrderNoAsc(test.getId());
        if (orderedQuestions.isEmpty() && test.getTestQuestions() != null && !test.getTestQuestions().isEmpty()) {
            orderedQuestions = test.getTestQuestions();
        }
        return orderedQuestions;
    }

    private DiagnosticRoomResponse buildDiagnosticRoomResponse(DiagnosticAttempt attempt) {
        DiagnosticTest test = attempt.getDiagnosticTest();
        List<DiagnosticTestQuestion> orderedQuestions = loadOrderedTestQuestions(test);

        Map<Long, Question> detailedQuestionMap = loadDetailedQuestionsForRoom(orderedQuestions);
        // Nạp bản nháp đáp án và cờ đã lưu trên DB để khôi phục đồng bộ khi resume/tải lại phòng thi
        Map<Long, DiagnosticAnswer> draftByQuestionId = indexAttemptAnswersByQuestionId(attempt.getId());

        long totalDurationSeconds = resolveTotalDurationSeconds(test);
        long remainingSeconds;
        if (attempt.getRemainingSeconds() != null) {
            // Ưu tiên số giây đã đồng bộ trên máy chủ để giữ nguyên thời gian khi crash/thoát ngang/tạm dừng
            remainingSeconds = Math.max(0L, Math.min(totalDurationSeconds, attempt.getRemainingSeconds()));
        } else {
            // Fallback cho dữ liệu lượt thi cũ chưa có cột remaining_seconds
            long elapsedSeconds = attempt.getStartedAt() != null
                    ? Math.max(0L, ChronoUnit.SECONDS.between(attempt.getStartedAt(), LocalDateTime.now()))
                    : 0L;
            remainingSeconds = Math.max(0L, totalDurationSeconds - elapsedSeconds);
        }

        return diagnosticRoomMapper.toRoomResponse(
                test,
                attempt,
                orderedQuestions,
                detailedQuestionMap,
                draftByQuestionId,
                remainingSeconds
        );
    }

    private int resolveTotalDurationSeconds(DiagnosticTest test) {
        int durationMinutes = (test != null && test.getDurationMinutes() != null)
                ? test.getDurationMinutes()
                : DEFAULT_DURATION_MINUTES;
        return Math.max(0, durationMinutes * (int) SECONDS_PER_MINUTE);
    }

    private Map<Long, Question> loadDetailedQuestionsForRoom(List<DiagnosticTestQuestion> orderedQuestions) {
        if (orderedQuestions == null || orderedQuestions.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> questionIds = orderedQuestions.stream()
                .map(tq -> tq.getQuestion().getId())
                .distinct()
                .toList();

        List<Question> detailedQuestions = questionRepo.findAllWithMediasAndParentByIdIn(questionIds);
        if (detailedQuestions.isEmpty()) {
            return orderedQuestions.stream()
                    .map(DiagnosticTestQuestion::getQuestion)
                    .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));
        }

        List<Long> parentIds = detailedQuestions.stream()
                .map(Question::getParent)
                .filter(Objects::nonNull)
                .map(Question::getId)
                .distinct()
                .toList();

        if (!parentIds.isEmpty()) {
            // Nạp sẵn media cho các câu hỏi cha (audio chung Part 3/4 hoặc ảnh bài đọc Part 6/7) trong 1 query
            Map<Long, Question> parentMap = questionRepo.findAllParentsWithMediasByIdIn(parentIds).stream()
                    .collect(Collectors.toMap(Question::getId, p -> p, (a, b) -> a));
            for (Question q : detailedQuestions) {
                if (q.getParent() != null && parentMap.containsKey(q.getParent().getId())) {
                    q.setParent(parentMap.get(q.getParent().getId()));
                }
            }
        }

        return detailedQuestions.stream()
                .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));
    }

    private List<Question> loadOrderedExamQuestionsWithAbilities(DiagnosticTest test) {
        if (test == null) {
            return Collections.emptyList();
        }
        List<DiagnosticTestQuestion> orderedLinks = diagnosticTestQuestionRepo
                .findAllByDiagnosticTestIdOrderByOrderNoAsc(test.getId());
        if (orderedLinks.isEmpty() && test.getTestQuestions() != null) {
            orderedLinks = test.getTestQuestions();
        }
        if (orderedLinks.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> orderedIds = orderedLinks.stream()
                .map(tq -> tq.getQuestion().getId())
                .distinct()
                .toList();

        Map<Long, Question> questionById = questionRepo.findAllWithAbilitiesByIdIn(orderedIds).stream()
                .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));

        List<Question> orderedQuestions = new ArrayList<>(orderedIds.size());
        for (Long qId : orderedIds) {
            Question loaded = questionById.get(qId);
            if (loaded != null) {
                orderedQuestions.add(loaded);
            }
        }
        return orderedQuestions;
    }

    private LearningPath resolveLearningPathForAttempt(Long userId, Long attemptId) {
        List<LearningPath> paths = learningPathRepo.findByUserIdOrderByCreatedAtDesc(userId);
        if (paths == null || paths.isEmpty()) {
            return null;
        }
        return paths.stream()
                .filter(lp -> lp.getDiagnosticAttempt() != null && Objects.equals(lp.getDiagnosticAttempt().getId(), attemptId))
                .findFirst()
                .orElse(paths.get(0));
    }

    /**
     * Tải toàn bộ câu hỏi thuộc đề thi kèm sẵn quan hệ Part và QuestionAbilities.
     * Dùng LEFT JOIN FETCH trong 1 truy vấn duy nhất để triệt tiêu lỗi N+1 Query khi chấm Tầng 1 & Tầng 2.
     */
    private Map<Long, Question> loadQuestionMapWithAbilities(DiagnosticTest test) {
        List<Long> questionIds = test.getTestQuestions().stream()
                .map(tq -> tq.getQuestion().getId())
                .collect(Collectors.toList());

        if (questionIds.isEmpty()) {
            List<DiagnosticTestQuestion> links = diagnosticTestQuestionRepo
                    .findAllByDiagnosticTestIdOrderByOrderNoAsc(test.getId());
            questionIds = links.stream()
                    .map(tq -> tq.getQuestion().getId())
                    .collect(Collectors.toList());
        }

        // Chuyển sang Map<questionId, Question> để tra cứu O(1) thay vì duyệt vòng lặp lồng nhau O(N*M)
        return questionRepo.findAllWithAbilitiesByIdIn(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, q -> q));
    }

    /**
     * Chấm đúng/sai từng câu trả lời và hợp nhất (upsert) với bản ghi nháp sẵn có trong DB.
     * SECURITY: Khử trùng lặp questionId nhằm ngăn client gửi lặp cùng 1 câu đúng nhiều lần để cộng dồn điểm.
     * HIBERNATE: Cập nhật trực tiếp trên các entity nháp đang được quản lý và chỉ thêm vào {@code attempt.getAnswers()}
     * những {@code questionId} chưa tồn tại trong collection để tránh trùng khóa {@code uk_diagnostic_answer}
     * và tránh xung đột với {@code CascadeType.ALL + orphanRemoval = true}.
     */
    private List<DiagnosticAnswer> buildAndSaveAnswers(
            DiagnosticAttempt attempt,
            List<SubmitDiagnosticRequest.AnswerItem> answerItems,
            Map<Long, Question> questionMap) {

        // Bước 1: Tải toàn bộ bản ghi nháp đã lưu từ DB theo questionId và ghi nhận các câu đã có trong collection attempt.getAnswers()
        Map<Long, DiagnosticAnswer> existingByQuestionId = indexAttemptAnswersByQuestionId(attempt.getId());
        Set<Long> existingInCollectionQuestionIds = attempt.getAnswers().stream()
                .filter(a -> a.getQuestion() != null && a.getQuestion().getId() != null)
                .map(a -> a.getQuestion().getId())
                .collect(Collectors.toSet());

        List<DiagnosticAnswer> result = new ArrayList<>();
        // Set ghi nhận các câu hỏi đã chấm trong lần nộp này — đảm bảo mỗi câu chỉ được tính tối đa 1 lần
        Set<Long> seenQuestionIds = new HashSet<>();

        // Bước 2: Chấm các đáp án client gửi lên khi nộp bài (ưu tiên cập nhật tại chỗ nếu đã có bản ghi nháp trong DB)
        if (answerItems != null) {
            for (SubmitDiagnosticRequest.AnswerItem item : answerItems) {
                if (item == null || item.getQuestionId() == null) {
                    continue;
                }
                if (!seenQuestionIds.add(item.getQuestionId())) {
                    log.warn("Bỏ qua questionId={} bị gửi trùng trong attemptId={}", item.getQuestionId(), attempt.getId());
                    continue;
                }

                // Kiểm tra câu hỏi có thực sự nằm trong đề thi hiện tại không (chống chèn câu lạ từ bên ngoài đề)
                Question question = questionMap.get(item.getQuestionId());
                if (question == null) {
                    log.warn("Bỏ qua questionId={} không thuộc đề thi attemptId={}", item.getQuestionId(), attempt.getId());
                    continue;
                }

                boolean isCorrect = isAnswerCorrect(question.getCorrectAnswer(), item.getUserAnswer());

                DiagnosticAnswer answer = existingByQuestionId.getOrDefault(question.getId(), new DiagnosticAnswer());
                answer.setDiagnosticAttempt(attempt);
                answer.setQuestion(question);
                answer.setUserAnswer(item.getUserAnswer());
                answer.setIsCorrect(isCorrect);
                answer.setIsFlagged(Boolean.TRUE.equals(item.getIsFlagged()));
                result.add(answer);
            }
        }

        // Bước 3: Bảo toàn các đáp án nháp đã lưu trên DB nhưng client gửi thiếu (vd mất kết nối hoặc payload thu gọn)
        for (Map.Entry<Long, DiagnosticAnswer> entry : existingByQuestionId.entrySet()) {
            Long questionId = entry.getKey();
            if (seenQuestionIds.contains(questionId)) {
                continue;
            }
            Question question = questionMap.get(questionId);
            if (question == null) {
                continue;
            }
            DiagnosticAnswer draftAnswer = entry.getValue();
            boolean isCorrect = isAnswerCorrect(question.getCorrectAnswer(), draftAnswer.getUserAnswer());
            draftAnswer.setDiagnosticAttempt(attempt);
            draftAnswer.setQuestion(question);
            draftAnswer.setIsCorrect(isCorrect);
            draftAnswer.setIsFlagged(Boolean.TRUE.equals(draftAnswer.getIsFlagged()));
            result.add(draftAnswer);
        }

        // Bước 4: Đồng bộ vào attempt.getAnswers() chỉ cho các questionId chưa tồn tại trong collection
        // (giúp AdaptivePathGeneratorServiceImpl và unit test đọc đủ đáp án mà không gây lỗi orphanRemoval/duplicate)
        for (DiagnosticAnswer answer : result) {
            Long questionId = answer.getQuestion() != null ? answer.getQuestion().getId() : null;
            if (questionId != null && existingInCollectionQuestionIds.add(questionId)) {
                attempt.getAnswers().add(answer);
            }
        }

        return result;
    }

    private Map<Long, DiagnosticAnswer> indexAttemptAnswersByQuestionId(Long attemptId) {
        if (attemptId == null) {
            return Collections.emptyMap();
        }
        return diagnosticAnswerRepo.findByDiagnosticAttemptIdWithQuestion(attemptId).stream()
                .filter(ans -> ans.getQuestion() != null)
                .collect(Collectors.toMap(
                        ans -> ans.getQuestion().getId(),
                        ans -> ans,
                        (first, second) -> first
                ));
    }

    /**
     * So sánh đáp án học viên chọn với đáp án đúng lưu trong DB.
     * Hỗ trợ đồng nhất cả định dạng {@code {"key": "A"}} (tạo từ Admin Question Bank),
     * {@code {"selected": "A"}} (từ FE gửi lên) và {@code {"selected": "A", "key": "A"}} (seed data).
     */
    private boolean isAnswerCorrect(String correctAnswerJson, String userAnswerJson) {
        if (correctAnswerJson == null || userAnswerJson == null) {
            return false;
        }
        String correctKey = extractAnswerKey(correctAnswerJson);
        String userKey = extractAnswerKey(userAnswerJson);

        if (correctKey != null && userKey != null) {
            return correctKey.equalsIgnoreCase(userKey);
        }

        return correctAnswerJson.replaceAll("\\s", "")
                .equalsIgnoreCase(userAnswerJson.replaceAll("\\s", ""));
    }

    private String extractAnswerKey(String jsonOrKey) {
        return examQuestionMapper.extractAnswerKey(jsonOrKey);
    }

    /**
     * Chấm điểm Tầng 1 (Macro - cấp Part):
     * Tính % câu đúng của từng Part trên TỔNG SỐ CÂU CỦA ĐỀ (kể cả câu/Part học viên bỏ trống),
     * sau đó tra TargetPartThreshold của mục tiêu AIM để phân 4 nhánh:
     * - score >= passScore (VD 80%)           → PASS (miễn học cả Part)
     * - confirmingScore <= score < passScore  → CONFIRM (cận chuẩn, xuống Tầng 2 lọc mốc nhẹ)
     * - fullPartThreshold <= score < confirm  → ABILITY_DIAGNOSTIC (Part yếu, xuống Tầng 2 lọc mốc chặt)
     * - score < fullPartThreshold (VD 35%)    → FULL_PART (mất gốc, học toàn bộ Part)
     */
    private List<PartDiagnosticResult> scoreAllParts(
            DiagnosticAttempt attempt,
            Long targetProfileId,
            List<DiagnosticAnswer> answers,
            Map<Long, Question> questionMap) {

        // Đưa danh sách đáp án về Map<questionId, DiagnosticAnswer> để tra cứu O(1); mergeFunction (first, second) -> first phòng trùng khóa
        Map<Long, DiagnosticAnswer> answerByQuestionId = answers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a, (first, second) -> first));

        // QUAN TRỌNG: Nhóm theo TOÀN BỘ câu hỏi của đề (questionMap.values()) thay vì theo answers học viên gửi lên.
        // Cách này đảm bảo: (1) bỏ trống câu không làm đội điểm %, (2) bỏ trắng cả 1 Part vẫn sinh kết quả 0% (FULL_PART).
        Map<Long, List<Question>> questionsByPart = new HashMap<>();
        for (Question q : questionMap.values()) {
            if (q != null && q.getPart() != null) {
                questionsByPart.computeIfAbsent(q.getPart().getId(), k -> new ArrayList<>()).add(q);
            }
        }

        // Tải toàn bộ 7 ngưỡng Part của mục tiêu AIM trong đúng 1 truy vấn để tránh N+1 Query trong vòng lặp bên dưới
        Map<Long, TargetPartThreshold> thresholdByPartId = targetPartThresholdRepo
                .findByTargetProfileId(targetProfileId)
                .stream()
                .collect(Collectors.toMap(t -> t.getPart().getId(), t -> t));

        List<PartDiagnosticResult> results = new ArrayList<>();

        for (Map.Entry<Long, List<Question>> entry : questionsByPart.entrySet()) {
            Long partId = entry.getKey();
            List<Question> partQuestions = entry.getValue();

            // Mẫu số là tổng câu của Part trong đề; câu nào học viên bỏ trống (ans == null) mặc định tính sai
            int total = partQuestions.size();
            int correct = (int) partQuestions.stream()
                    .filter(q -> {
                        DiagnosticAnswer ans = answerByQuestionId.get(q.getId());
                        return ans != null && Boolean.TRUE.equals(ans.getIsCorrect());
                    })
                    .count();
            float score = total > 0 ? (correct * 100.0f) / total : 0.0f;

            // Tra ngưỡng động từ DB; nếu Admin chưa cấu hình ngưỡng cho Part này thì fallback về ABILITY_DIAGNOSTIC để không bỏ sót lộ trình
            TargetPartThreshold threshold = thresholdByPartId.get(partId);
            if (threshold == null) {
                log.warn("Chưa cấu hình TargetPartThreshold cho partId={}, targetProfileId={}", partId, targetProfileId);
            }

            EPartDirective directive = threshold != null
                    ? threshold.determineDirective(score)
                    : EPartDirective.ABILITY_DIAGNOSTIC;

            PartDiagnosticResult partResult = new PartDiagnosticResult();
            partResult.setDiagnosticAttempt(attempt);
            // Dùng getReferenceById để lấy JPA proxy gán khóa ngoại mà không tốn thêm 1 câu lệnh SELECT vào bảng parts
            partResult.setPart(partRepo.getReferenceById(partId));
            partResult.setScore(score);
            partResult.setDirective(directive);
            results.add(partResult);
        }

        return results;
    }

    /**
     * Chấm điểm Tầng 2 (Micro - cấp Ability):
     * Chỉ áp dụng cho các Part có directive là CONFIRM hoặc ABILITY_DIAGNOSTIC.
     * Đánh giá NHỊ PHÂN (WEAK vs STABLE) dựa trên 2 mốc cắt của AbilityEvaluationRule:
     * - Nhánh CONFIRM            → so với developingThreshold (mẫu 50%, lọc thoáng vì Part đã gần đạt)
     * - Nhánh ABILITY_DIAGNOSTIC → so với stableThreshold (mẫu 75%, siết chặt vì Part đang yếu)
     * - Nếu số câu hỏi của Ability < minEvidenceCount → gắn UNCERTAIN (chưa đủ bằng chứng kết luận).
     */
    private void evaluateAndSaveUserAbilities(
            DiagnosticAttempt attempt,
            List<PartDiagnosticResult> partResults,
            Long targetProfileId,
            List<DiagnosticAnswer> answers,
            Map<Long, Question> questionMap) {

        // Tải toàn bộ AbilityEvaluationRule trong 1 query để tra cứu O(1), tránh query lẻ trong vòng lặp
        Map<Long, AbilityEvaluationRule> ruleByAbilityId = abilityRuleRepo.findAllWithDetails()
                .stream()
                .filter(r -> r.getAbility() != null)
                .collect(Collectors.toMap(r -> r.getAbility().getId(), r -> r));

        // Nạp snapshot UserAbility hiện có để đồng bộ tại chỗ theo khóa (partId, abilityId),
        // tránh Hibernate flush INSERT trước DELETE gây trùng UNIQUE uk_user_ability_part khi học viên thi lại.
        List<UserAbility> existingAbilities = userAbilityRepo.findByUserIdWithDetails(attempt.getUser().getId());
        Map<String, UserAbility> existingByKey = new LinkedHashMap<>();
        List<UserAbility> abilitiesToDelete = new ArrayList<>();
        for (UserAbility existing : existingAbilities) {
            if (existing.getPart() != null && existing.getAbility() != null) {
                String key = existing.getPart().getId() + ":" + existing.getAbility().getId();
                UserAbility previous = existingByKey.putIfAbsent(key, existing);
                if (previous != null) {
                    abilitiesToDelete.add(existing);
                }
            } else {
                abilitiesToDelete.add(existing);
            }
        }

        Map<Long, DiagnosticAnswer> answerByQuestionId = answers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a, (first, second) -> first));

        Set<String> matchedKeys = new HashSet<>();
        List<UserAbility> userAbilitiesToSave = new ArrayList<>();

        for (PartDiagnosticResult partResult : partResults) {
            EPartDirective directive = partResult.getDirective();
            // Bỏ qua Tầng 2 đối với PASS (đã vững cả Part) và FULL_PART (học toàn bộ Part, không cần lọc Ability)
            if (directive == EPartDirective.PASS || directive == EPartDirective.FULL_PART) {
                continue;
            }

            Long partId = partResult.getPart().getId();
            Map<Long, AbilityStat> statMap = calculateAbilityStats(partId, answerByQuestionId, questionMap);

            for (Map.Entry<Long, AbilityStat> entry : statMap.entrySet()) {
                Long abilityId = entry.getKey();
                AbilityStat stat = entry.getValue();
                float accuracyRate = stat.totalQuestions > 0
                        ? (stat.correctQuestions * 100.0f) / stat.totalQuestions
                        : 0.0f;

                AbilityEvaluationRule rule = ruleByAbilityId.get(abilityId);
                EAbilityStatus status;
                if (rule != null) {
                    int minEvidence = rule.getMinEvidenceCount() != null ? rule.getMinEvidenceCount() : MIN_EVIDENCE_COUNT_FALLBACK;
                    if (stat.totalQuestions < minEvidence) {
                        // Số câu hỏi xuất hiện trong đề quá ít, chưa đủ độ tin cậy thống kê để kết luận WEAK hay STABLE
                        status = EAbilityStatus.UNCERTAIN;
                    } else {
                        // Đánh giá nhị phân: rule.isWeak tự chọn mốc developingThreshold (CONFIRM) hoặc stableThreshold (ABILITY_DIAGNOSTIC)
                        status = rule.isWeak(accuracyRate, directive) ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
                    }
                } else {
                    // Fallback an toàn khi Admin chưa cấu hình rule cho Ability này trong DB
                    log.warn("Chưa cấu hình AbilityEvaluationRule cho abilityId={}, áp dụng ngưỡng fallback", abilityId);
                    float cutoff = (directive == EPartDirective.CONFIRM) ? DEFAULT_CONFIRM_CUTOFF : DEFAULT_WEAK_CUTOFF;
                    status = accuracyRate < cutoff ? EAbilityStatus.WEAK : EAbilityStatus.STABLE;
                }

                String key = partId + ":" + abilityId;
                matchedKeys.add(key);
                UserAbility existing = existingByKey.get(key);
                UserAbility userAbility = existing != null ? existing : new UserAbility();
                if (existing == null) {
                    userAbility.setUser(attempt.getUser());
                    userAbility.setAbility(buildAbilityRef(abilityId, stat.abilityObj));
                    userAbility.setPart(partRepo.getReferenceById(partId));
                }
                userAbility.setStatus(status);
                userAbility.setAccuracyRate(accuracyRate);
                userAbility.setEvidenceCount(stat.totalQuestions);
                userAbilitiesToSave.add(userAbility);
            }
        }

        // Xóa trước các snapshot Ability không còn xuất hiện trong lần chẩn đoán mới (flush ngay để bảo đảm thứ tự DELETE -> INSERT)
        for (Map.Entry<String, UserAbility> entry : existingByKey.entrySet()) {
            if (!matchedKeys.contains(entry.getKey())) {
                abilitiesToDelete.add(entry.getValue());
            }
        }
        if (!abilitiesToDelete.isEmpty()) {
            userAbilityRepo.deleteAll(abilitiesToDelete);
            userAbilityRepo.flush();
        }

        // Lưu hàng loạt 1 lần (Batch Save) thay vì gọi save() lẻ trong vòng lặp để tối ưu hiệu năng ghi DB
        if (!userAbilitiesToSave.isEmpty()) {
            userAbilityRepo.saveAll(userAbilitiesToSave);
        }
    }

    /**
     * Tính thống kê đúng/sai cho từng Ability trong một Part dựa trên TOÀN BỘ câu hỏi của đề.
     * Lưu ý: 1 câu hỏi có thể gắn nhiều Ability (quan hệ N-N qua QuestionAbility), nên kết quả câu đó
     * được cộng vào tất cả Ability liên quan; câu học viên bỏ trống vẫn tính vào totalQuestions (và tính sai).
     */
    private Map<Long, AbilityStat> calculateAbilityStats(
            Long partId,
            Map<Long, DiagnosticAnswer> answerByQuestionId,
            Map<Long, Question> questionMap) {

        Map<Long, AbilityStat> statMap = new HashMap<>();
        for (Question question : questionMap.values()) {
            if (question == null || question.getPart() == null) continue;
            if (!question.getPart().getId().equals(partId)) continue;

            DiagnosticAnswer answer = answerByQuestionId.get(question.getId());
            boolean correct = answer != null && Boolean.TRUE.equals(answer.getIsCorrect());

            if (question.getQuestionAbilities() != null) {
                for (QuestionAbility qa : question.getQuestionAbilities()) {
                    Ability ability = qa.getAbility();
                    if (ability == null) continue;
                    AbilityStat stat = statMap.computeIfAbsent(ability.getId(),
                            k -> new AbilityStat(ability.getId(), ability));
                    stat.totalQuestions++;
                    if (correct) stat.correctQuestions++;
                }
            }
        }
        return statMap;
    }

    /**
     * Đồng bộ cập nhật mục tiêu AIM của học viên nếu chưa có hoặc có thay đổi khi nộp bài chẩn đoán.
     */
    private void syncUserTargetProfile(User user, TargetProfile targetProfile) {
        if (user == null || targetProfile == null) {
            return;
        }
        if (user.getTargetProfile() == null
                || !targetProfile.getId().equals(user.getTargetProfile().getId())) {
            user.setTargetProfile(targetProfile);
            userRepo.save(user);
        }
    }

    /**
     * Xây dựng reference Ability để gán vào UserAbility — tránh tạo thêm proxy thừa.
     */
    private Ability buildAbilityRef(Long abilityId, Ability loaded) {
        if (loaded != null) return loaded;
        Ability ref = new Ability();
        ref.setId(abilityId);
        return ref;
    }

    // =========================================================================
    // INNER CLASSES
    // =========================================================================

    private static class AbilityStat {
        final Long abilityId;
        final Ability abilityObj;
        int totalQuestions = 0;
        int correctQuestions = 0;

        AbilityStat(Long abilityId, Ability abilityObj) {
            this.abilityId = abilityId;
            this.abilityObj = abilityObj;
        }
    }
}
