package com.example.be.mapper.content;

import com.example.be.dto.response.content.LessonProgressResponse;
import com.example.be.dto.response.content.UserLessonDetailResponse;
import com.example.be.dto.response.content.UserLessonNavItemResponse;
import com.example.be.dto.response.content.UserLessonReviewQuestionResponse;
import com.example.be.dto.response.content.UserLessonReviewQuestionResponse.ReviewExplanationItem;
import com.example.be.dto.response.content.UserLessonReviewQuestionResponse.ReviewOptionItem;
import com.example.be.dto.response.content.UserLessonReviewQuestionResponse.ReviewVocabularyItem;
import com.example.be.dto.response.question.ExamOptionResponse;
import com.example.be.dto.response.question.QuestionExplanationResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.content.Lesson;
import com.example.be.entity.content.LessonProgress;
import com.example.be.entity.content.Module;
import com.example.be.entity.content.Part;
import com.example.be.entity.question.PracticeQuestion;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionMedia;
import com.example.be.enums.ability.ESection;
import com.example.be.enums.media.EMediaKind;
import com.example.be.mapper.question.ExamQuestionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Mapper chuyên biệt chuyển đổi Entity sang DTO cho màn hình Phòng học bài giảng Video (UC11)
 * và kết quả đồng bộ tiến độ xem bài giảng (LessonProgress).
 * Tái sử dụng {@link ExamQuestionMapper} để bóc tách JSON câu hỏi, đáp án, giải thích và media theo chuẩn chung.
 */
@Component
@RequiredArgsConstructor
public class UserLessonMapper {

    private static final String DEFAULT_PART_NAME = "Chuyên đề tổng hợp";
    private static final int FULL_PERCENT = 100;
    private static final int ZERO_VALUE = 0;

    private final ExamQuestionMapper examQuestionMapper;

    /**
     * Chuyển đổi một bài học cùng tiến độ của học viên sang mục hiển thị trong sidebar điều hướng.
     *
     * @param lesson             Bài học đã xuất bản trong Module
     * @param progress           Bản ghi tiến độ của học viên (có thể null nếu chưa từng xem)
     * @param inheritedCompleted Cờ xác nhận toàn bộ bài học trong Module đã được bảo lưu hoàn thành (BR06)
     * @return {@link UserLessonNavItemResponse}
     */
    public UserLessonNavItemResponse toNavItemResponse(
            Lesson lesson,
            LessonProgress progress,
            boolean inheritedCompleted
    ) {
        boolean isCompleted = inheritedCompleted
                || (progress != null && Boolean.TRUE.equals(progress.getIsCompleted()));
        int watchPercent = isCompleted
                ? FULL_PERCENT
                : (progress != null ? clampPercent(progress.getWatchPercent()) : ZERO_VALUE);

        return UserLessonNavItemResponse.builder()
                .id(lesson.getId())
                .orderNo(lesson.getOrderNo())
                .title(lesson.getTitle())
                .lessonType(lesson.getLessonType())
                .durationSeconds(safeNonNegative(lesson.getDurationSeconds()))
                .isCompleted(isCompleted)
                .watchPercent(watchPercent)
                .build();
    }

    /**
     * Tổng hợp trọn vẹn dữ liệu Phòng học bài giảng Video (UC11) cho học viên.
     */
    public UserLessonDetailResponse toUserLessonDetailResponse(
            Lesson lesson,
            LessonProgress progress,
            boolean inheritedCompleted,
            boolean inRoadmap,
            int requiredWatchPercent,
            int moduleProgressPercent,
            int completedVideoLessons,
            int totalVideoLessons,
            int requiredCompletionRate,
            boolean moduleTestUnlocked,
            Long prevLessonId,
            Lesson nextLesson,
            List<UserLessonNavItemResponse> moduleLessons,
            List<UserLessonReviewQuestionResponse> reviewQuestions
    ) {
        Module module = lesson.getModule();
        Part part = module != null ? module.getPart() : null;
        Ability ability = lesson.getAbility();

        boolean isCompleted = inheritedCompleted
                || (progress != null && Boolean.TRUE.equals(progress.getIsCompleted()));
        int watchedSeconds = progress != null ? safeNonNegative(progress.getWatchedSeconds()) : ZERO_VALUE;
        int lastPositionSeconds = progress != null ? safeNonNegative(progress.getLastPositionSeconds()) : ZERO_VALUE;
        int watchPercent = progress != null
                ? clampPercent(progress.getWatchPercent())
                : (isCompleted ? FULL_PERCENT : ZERO_VALUE);

        return UserLessonDetailResponse.builder()
                .id(lesson.getId())
                .moduleId(module != null ? module.getId() : null)
                .moduleTitle(module != null ? module.getTitle() : "")
                .partName(part != null ? part.getName() : DEFAULT_PART_NAME)
                .section(resolveSection(part))
                .title(lesson.getTitle())
                .orderNo(lesson.getOrderNo())
                .lessonType(lesson.getLessonType())
                .descriptions(lesson.getDescriptions())
                .videoUrl(lesson.getVideoUrl())
                .audioUrl(lesson.getAudioUrl())
                .imageUrl(lesson.getImageUrl())
                .durationSeconds(safeNonNegative(lesson.getDurationSeconds()))
                .isFree(Boolean.TRUE.equals(lesson.getIsFree()))
                .abilityName(ability != null ? ability.getName() : null)
                .inRoadmap(inRoadmap)
                .watchedSeconds(watchedSeconds)
                .lastPositionSeconds(lastPositionSeconds)
                .watchPercent(watchPercent)
                .requiredWatchPercent(requiredWatchPercent)
                .isCompleted(isCompleted)
                .completedAt(progress != null ? progress.getCompletedAt() : null)
                .moduleProgressPercent(clampPercent(moduleProgressPercent))
                .completedVideoLessons(Math.max(ZERO_VALUE, completedVideoLessons))
                .totalVideoLessons(Math.max(ZERO_VALUE, totalVideoLessons))
                .requiredCompletionRate(requiredCompletionRate)
                .moduleTestUnlocked(moduleTestUnlocked)
                .prevLessonId(prevLessonId)
                .nextLessonId(nextLesson != null ? nextLesson.getId() : null)
                .nextLessonType(nextLesson != null ? nextLesson.getLessonType() : null)
                .moduleLessons(moduleLessons != null ? moduleLessons : Collections.emptyList())
                .reviewQuestions(reviewQuestions != null ? reviewQuestions : Collections.emptyList())
                .build();
    }

    /**
     * Chuyển đổi kết quả sau khi lưu tiến độ bài giảng và tính lại tiến độ Module sang DTO phản hồi.
     */
    public LessonProgressResponse toLessonProgressResponse(
            LessonProgress progress,
            int effectiveDuration,
            int requiredWatchPercent,
            boolean justCompleted,
            int moduleProgressPercent,
            int completedVideoLessons,
            int totalVideoLessons,
            int requiredCompletionRate,
            boolean moduleTestUnlocked,
            boolean moduleTestJustUnlocked
    ) {
        return LessonProgressResponse.builder()
                .lessonId(progress.getLesson() != null ? progress.getLesson().getId() : null)
                .watchedSeconds(safeNonNegative(progress.getWatchedSeconds()))
                .lastPositionSeconds(safeNonNegative(progress.getLastPositionSeconds()))
                .durationSeconds(Math.max(ZERO_VALUE, effectiveDuration))
                .watchPercent(clampPercent(progress.getWatchPercent()))
                .requiredWatchPercent(requiredWatchPercent)
                .isCompleted(Boolean.TRUE.equals(progress.getIsCompleted()))
                .justCompleted(justCompleted)
                .completedAt(progress.getCompletedAt())
                .moduleProgressPercent(clampPercent(moduleProgressPercent))
                .completedVideoLessons(Math.max(ZERO_VALUE, completedVideoLessons))
                .totalVideoLessons(Math.max(ZERO_VALUE, totalVideoLessons))
                .requiredCompletionRate(requiredCompletionRate)
                .moduleTestUnlocked(moduleTestUnlocked)
                .moduleTestJustUnlocked(moduleTestJustUnlocked)
                .build();
    }

    /**
     * Chuyển đổi danh sách PracticeQuestion gắn trên bài giảng Video sang danh sách câu hỏi ôn tập cho FE.
     *
     * @param practiceQuestions Danh sách PracticeQuestion (đã JOIN FETCH question và parent)
     * @param mediaByQuestionId Map danh sách QuestionMedia theo questionId (đã nạp theo lô 1 query IN)
     * @return Danh sách {@link UserLessonReviewQuestionResponse}
     */
    public List<UserLessonReviewQuestionResponse> toReviewQuestionResponses(
            List<PracticeQuestion> practiceQuestions,
            Map<Long, List<QuestionMedia>> mediaByQuestionId
    ) {
        if (practiceQuestions == null || practiceQuestions.isEmpty()) {
            return Collections.emptyList();
        }

        List<UserLessonReviewQuestionResponse> results = new ArrayList<>(practiceQuestions.size());
        for (PracticeQuestion pq : practiceQuestions) {
            if (pq == null || pq.getQuestion() == null) {
                continue;
            }
            results.add(mapSingleReviewQuestion(pq, mediaByQuestionId));
        }
        return results;
    }

    /**
     * Chuyển đổi 1 bản ghi PracticeQuestion sang DTO câu hỏi ôn tập kèm ngữ cảnh cha (nếu là câu hỏi chùm).
     */
    private UserLessonReviewQuestionResponse mapSingleReviewQuestion(
            PracticeQuestion pq,
            Map<Long, List<QuestionMedia>> mediaByQuestionId
    ) {
        Question question = pq.getQuestion();
        Question parent = question.getParent();
        Map<Long, List<QuestionMedia>> safeMediaMap = mediaByQuestionId != null
                ? mediaByQuestionId
                : Collections.emptyMap();

        // Bước 1: Tái sử dụng ExamQuestionMapper để bóc tách đề bài, phương án và media của câu hỏi
        String questionText = examQuestionMapper.extractFirstTextField(
                question.getQuestionData(), "text", "question", "prompt", "content"
        );
        if (questionText == null) {
            questionText = question.getName() != null ? question.getName() : "";
        }

        List<ReviewOptionItem> options = mapReviewOptions(examQuestionMapper.extractOptions(question.getQuestionData()));
        List<QuestionMedia> ownMedias = safeMediaMap.get(question.getId());
        String imageUrl = firstNonBlank(
                examQuestionMapper.findMediaUrlInList(ownMedias, EMediaKind.IMAGE),
                examQuestionMapper.extractFirstTextField(question.getQuestionData(), "imageUrl", "image_url")
        );
        String audioUrl = firstNonBlank(
                examQuestionMapper.findMediaUrlInList(ownMedias, EMediaKind.AUDIO),
                examQuestionMapper.findMediaUrlInList(ownMedias, EMediaKind.VIDEO),
                examQuestionMapper.extractFirstTextField(question.getQuestionData(), "audioUrl", "audio_url")
        );

        // Bước 2: Nếu là câu hỏi con thuộc chùm (Part 3, 4, 6, 7), bóc tách thêm ngữ cảnh & media riêng của câu hỏi cha
        String parentContextText = null;
        String parentImageUrl = null;
        String parentAudioUrl = null;
        if (parent != null) {
            parentContextText = examQuestionMapper.extractFirstTextField(
                    parent.getQuestionData(), "passage", "context", "text", "content"
            );
            List<QuestionMedia> parentMedias = safeMediaMap.get(parent.getId());
            parentImageUrl = firstNonBlank(
                    examQuestionMapper.findMediaUrlInList(parentMedias, EMediaKind.IMAGE),
                    examQuestionMapper.extractFirstTextField(parent.getQuestionData(), "imageUrl", "image_url")
            );
            parentAudioUrl = firstNonBlank(
                    examQuestionMapper.findMediaUrlInList(parentMedias, EMediaKind.AUDIO),
                    examQuestionMapper.findMediaUrlInList(parentMedias, EMediaKind.VIDEO),
                    examQuestionMapper.extractFirstTextField(parent.getQuestionData(), "audioUrl", "audio_url")
            );
        }

        // Bước 3: Tái sử dụng ExamQuestionMapper để bóc tách đáp án đúng và lời giải chuẩn BR14
        String extractedKey = examQuestionMapper.extractAnswerKey(question.getCorrectAnswer());
        String correctAnswer = extractedKey != null ? extractedKey : "";
        ReviewExplanationItem explanation = mapReviewExplanation(examQuestionMapper.resolveExplanation(question));

        return UserLessonReviewQuestionResponse.builder()
                .id(pq.getId())
                .questionId(question.getId())
                .orderNo(pq.getOrderNo())
                .points(pq.getPoints())
                .questionText(questionText)
                .imageUrl(imageUrl)
                .audioUrl(audioUrl)
                .parentContextText(parentContextText)
                .parentImageUrl(parentImageUrl)
                .parentAudioUrl(parentAudioUrl)
                .options(options)
                .correctAnswer(correctAnswer)
                .explanation(explanation)
                .build();
    }

    private List<ReviewOptionItem> mapReviewOptions(List<ExamOptionResponse> options) {
        if (options == null || options.isEmpty()) {
            return Collections.emptyList();
        }
        return options.stream()
                .map(opt -> ReviewOptionItem.builder()
                        .key(opt.getKey())
                        .text(opt.getText())
                        .build())
                .toList();
    }

    private ReviewExplanationItem mapReviewExplanation(QuestionExplanationResponse explanation) {
        if (explanation == null) {
            return null;
        }
        List<ReviewVocabularyItem> vocabList = explanation.getVocabulary() != null
                ? explanation.getVocabulary().stream()
                        .map(v -> ReviewVocabularyItem.builder()
                                .word(v.getWord())
                                .type(v.getType())
                                .meaning(v.getMeaning())
                                .build())
                        .toList()
                : Collections.emptyList();

        return ReviewExplanationItem.builder()
                .transcript(explanation.getTranscript())
                .translation(explanation.getTranslation())
                .clue(explanation.getClue())
                .analysis(explanation.getAnalysis())
                .vocabulary(vocabList)
                .build();
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return null;
    }

    private ESection resolveSection(Part part) {
        return (part != null && part.getSections() != null) ? part.getSections() : ESection.READING;
    }

    private int safeNonNegative(Integer value) {
        return value != null && value > ZERO_VALUE ? value : ZERO_VALUE;
    }

    private int clampPercent(Integer value) {
        if (value == null || value < ZERO_VALUE) {
            return ZERO_VALUE;
        }
        return Math.min(value, FULL_PERCENT);
    }
}
