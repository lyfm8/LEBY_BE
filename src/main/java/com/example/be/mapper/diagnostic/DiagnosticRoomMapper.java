package com.example.be.mapper.diagnostic;

import com.example.be.dto.response.diagnostic.DiagnosticDraftAnswerResponse;
import com.example.be.dto.response.diagnostic.DiagnosticOptionResponse;
import com.example.be.dto.response.diagnostic.DiagnosticQuestionResponse;
import com.example.be.dto.response.diagnostic.DiagnosticRoomResponse;
import com.example.be.dto.response.diagnostic.StartDiagnosticResponse;
import com.example.be.entity.content.Part;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.question.DiagnosticTestQuestion;
import com.example.be.entity.question.Question;
import com.example.be.mapper.question.ExamQuestionMapper;
import com.example.be.mapper.question.ExamQuestionMapper.MappedQuestionContent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Mapper chuyển đổi dữ liệu Đề thi và Câu hỏi sang các DTO phục vụ Phòng thi chẩn đoán (UC06).
 * Tái sử dụng {@link ExamQuestionMapper} để parse ngữ cảnh câu hỏi, passage và media;
 * tuyệt đối không trả ra trường đáp án đúng hay lời giải chi tiết trong quá trình thi.
 */
@Component
public class DiagnosticRoomMapper {

    private final ExamQuestionMapper examQuestionMapper;

    @Autowired
    public DiagnosticRoomMapper(ExamQuestionMapper examQuestionMapper) {
        this.examQuestionMapper = examQuestionMapper;
    }

    /**
     * Constructor dự phòng giữ tương thích cho các unit test khởi tạo trực tiếp với {@link ObjectMapper}.
     */
    public DiagnosticRoomMapper(ObjectMapper objectMapper) {
        this(new ExamQuestionMapper(objectMapper));
    }

    /**
     * Ánh xạ thông tin lượt làm bài chẩn đoán vừa khởi tạo hoặc khôi phục sang {@link StartDiagnosticResponse}.
     */
    public StartDiagnosticResponse toStartResponse(
            DiagnosticAttempt attempt,
            DiagnosticTest test,
            Long targetProfileId
    ) {
        return StartDiagnosticResponse.builder()
                .attemptId(attempt.getId())
                .diagnosticTestId(test.getId())
                .targetProfileId(targetProfileId)
                .startedAt(attempt.getStartedAt())
                .durationMinutes(test.getDurationMinutes())
                .build();
    }

    /**
     * Ánh xạ lượt làm bài chẩn đoán và danh sách câu hỏi đã nạp chi tiết sang DTO phòng thi (không kèm nháp).
     * Giữ lại overload 5 tham số để tương thích ngược với các unit test hiện có.
     */
    public DiagnosticRoomResponse toRoomResponse(
            DiagnosticTest test,
            DiagnosticAttempt attempt,
            List<DiagnosticTestQuestion> orderedQuestions,
            Map<Long, Question> detailedQuestionMap,
            long remainingSeconds
    ) {
        return toRoomResponse(
                test,
                attempt,
                orderedQuestions,
                detailedQuestionMap,
                Collections.emptyMap(),
                remainingSeconds
        );
    }

    /**
     * Ánh xạ lượt làm bài chẩn đoán, danh sách câu hỏi đã nạp chi tiết và đáp án nháp từ DB sang DTO phòng thi.
     * Tuyệt đối không trả ra đáp án đúng hay giải thích chi tiết trong lúc làm bài.
     */
    public DiagnosticRoomResponse toRoomResponse(
            DiagnosticTest test,
            DiagnosticAttempt attempt,
            List<DiagnosticTestQuestion> orderedQuestions,
            Map<Long, Question> detailedQuestionMap,
            Map<Long, DiagnosticAnswer> draftByQuestionId,
            long remainingSeconds
    ) {
        // Sắp xếp danh sách câu hỏi theo orderNo tăng dần để bảo đảm thứ tự hiển thị chuẩn đề thi
        List<DiagnosticTestQuestion> safeOrdered = orderedQuestions != null
                ? orderedQuestions.stream().sorted(Comparator.comparing(DiagnosticTestQuestion::getOrderNo)).toList()
                : Collections.emptyList();

        List<DiagnosticQuestionResponse> questionResponses = new ArrayList<>(safeOrdered.size());
        List<DiagnosticDraftAnswerResponse> draftAnswers = new ArrayList<>();

        for (DiagnosticTestQuestion tq : safeOrdered) {
            if (tq.getQuestion() == null) {
                continue;
            }
            Long questionId = tq.getQuestion().getId();
            Question detailed = detailedQuestionMap != null
                    ? detailedQuestionMap.getOrDefault(questionId, tq.getQuestion())
                    : tq.getQuestion();
            questionResponses.add(toQuestionResponse(tq, detailed));

            // Chỉ đẩy bản ghi vào draftAnswers khi học viên đã chọn đáp án hoặc đã gắn cờ đánh dấu
            DiagnosticAnswer draft = draftByQuestionId != null ? draftByQuestionId.get(questionId) : null;
            if (draft != null) {
                String selectedKey = examQuestionMapper.extractAnswerKey(draft.getUserAnswer());
                boolean isFlagged = Boolean.TRUE.equals(draft.getIsFlagged());
                if (selectedKey != null || isFlagged) {
                    draftAnswers.add(DiagnosticDraftAnswerResponse.builder()
                            .questionId(questionId)
                            .orderNo(tq.getOrderNo())
                            .selectedOption(selectedKey)
                            .isFlagged(isFlagged)
                            .build());
                }
            }
        }

        Long targetProfileId = attempt.getTargetProfile() != null
                ? attempt.getTargetProfile().getId()
                : (attempt.getUser() != null && attempt.getUser().getTargetProfile() != null
                        ? attempt.getUser().getTargetProfile().getId()
                        : null);

        return DiagnosticRoomResponse.builder()
                .attemptId(attempt.getId())
                .testId(test.getId())
                .targetProfileId(targetProfileId)
                .title(test.getTitle())
                .description(test.getDescription())
                .durationMinutes(test.getDurationMinutes())
                .startedAt(attempt.getStartedAt())
                .remainingSeconds(Math.max(0L, remainingSeconds))
                .totalQuestions(questionResponses.size())
                .questions(questionResponses)
                .draftAnswers(draftAnswers)
                .build();
    }

    /**
     * Ánh xạ một mục câu hỏi trong đề thi sang DTO hiển thị trong phòng thi chẩn đoán.
     */
    public DiagnosticQuestionResponse toQuestionResponse(DiagnosticTestQuestion testQuestion, Question question) {
        MappedQuestionContent content = examQuestionMapper.extractQuestionContent(question, null);
        List<DiagnosticOptionResponse> options = content.getOptions().stream()
                .map(opt -> DiagnosticOptionResponse.builder()
                        .key(opt.getKey())
                        .text(opt.getText())
                        .build())
                .toList();

        return DiagnosticQuestionResponse.builder()
                .questionId(content.getQuestionId())
                .orderNo(testQuestion.getOrderNo())
                .parentId(content.getParentId())
                .partId(content.getPartId())
                .partNo(content.getPartNo())
                .partName(content.getPartName())
                .section(content.getSection())
                .title(content.getTitle())
                .instruction(content.getInstruction())
                .passage(content.getPassage())
                .audioUrl(content.getAudioUrl())
                .imageUrl(content.getImageUrl())
                .isGroupQuestion(content.getIsGroupQuestion())
                .options(options)
                .build();
    }

    /**
     * Suy luận số thứ tự Part (1..7) từ tên Part hoặc ID của Part.
     */
    public int resolvePartNumber(Part part) {
        return examQuestionMapper.resolvePartNumber(part);
    }
}
