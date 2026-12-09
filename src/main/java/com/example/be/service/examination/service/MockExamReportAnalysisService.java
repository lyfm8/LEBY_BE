package com.example.be.service.examination.service;

import com.example.be.dto.response.mockexam.MockExamReportResponse;
import com.example.be.dto.response.mockexam.MockExamSubmitResponse;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.DiagnosticTest;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.Question;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.setting.TargetPartThreshold;
import com.example.be.entity.setting.ToeicScoreConversion;
import com.example.be.entity.user.TargetProfile;
import com.example.be.enums.diagnostic.EExamTag;

import java.util.List;
import java.util.Map;

/**
 * Service chuyên trách nghiệp vụ phân tích, quy đổi điểm TOEIC chuẩn ETS (10 - 990),
 * đánh giá điều kiện mở khóa xem đáp án theo AIM và tổng hợp Báo cáo nghiệm thu đầu ra Trước vs Sau (UC17, UC18, BR15).
 */
public interface MockExamReportAnalysisService {

    /**
     * Xác định lượt thi thử có được phép mở xem đáp án và lời giải chi tiết hay không:
     * đề luyện tập (PRACTICE) luôn cho xem; đề đầu ra (OUTPUT) chỉ mở khi đạt mục tiêu AIM.
     *
     * @param examTag         Nhãn loại đề (PRACTICE hoặc OUTPUT)
     * @param totalToeicScore Tổng điểm quy đổi ETS TOEIC (10 - 990)
     * @param targetScore     Mục tiêu AIM của học viên (có thể null)
     * @return {@code true} nếu được phép xem đáp án & lời giải
     */
    boolean isReviewUnlocked(EExamTag examTag, int totalToeicScore, Integer targetScore);

    /**
     * Tính tổng điểm quy đổi TOEIC, đánh giá trạng thái đạt AIM và kết xuất {@link MockExamSubmitResponse}.
     *
     * @param attempt        Lượt thi đã nộp
     * @param test           Đề thi tương ứng
     * @param listeningScore Điểm Listening (5 - 495)
     * @param readingScore   Điểm Reading (5 - 495)
     * @param totalCorrect   Tổng số câu trả lời đúng
     * @param totalQuestions Tổng số câu hỏi của đề
     * @param targetScore    Mục tiêu AIM của học viên (có thể null)
     * @return DTO tóm tắt kết quả sau khi nộp bài
     */
    MockExamSubmitResponse buildSubmitResponse(
            DiagnosticAttempt attempt,
            DiagnosticTest test,
            int listeningScore,
            int readingScore,
            int totalCorrect,
            int totalQuestions,
            Integer targetScore
    );

    /**
     * Phân tích toàn diện lượt thi thử TOEIC 200 câu và kết xuất {@link MockExamReportResponse}:
     * - Với đề {@code PRACTICE}: chỉ tính điểm quy đổi 990 và thống kê 7 Part cơ bản.
     * - Với đề {@code OUTPUT}: đối sánh Trước vs Sau (Radar BR15), phân tích Ability theo ngưỡng và sinh khuyến nghị UC18.
     *
     * @param mockAttempt       Lượt thi thử đã hoàn thành
     * @param afterPartResults  Kết quả từng Part của lượt thi thử
     * @param mockAnswers       Danh sách câu trả lời của học viên
     * @param examQuestions     Toàn bộ câu hỏi của đề (đã nạp Part và QuestionAbilities)
     * @param beforePartResults Kết quả 7 Part của bài chẩn đoán đầu vào (phục vụ đối sánh OUTPUT)
     * @param abilityRules      Quy tắc đánh giá Ability cấu hình trong hệ thống
     * @param thresholdByPartId Ngưỡng đạt từng Part theo TargetProfile
     * @param conversionMap     Bảng quy đổi điểm chuẩn ETS
     * @param targetProfile     Mục tiêu AIM hiệu lực của học viên
     * @return Báo cáo kết quả thi thử hoàn chỉnh
     */
    MockExamReportResponse buildReportResponse(
            DiagnosticAttempt mockAttempt,
            List<PartDiagnosticResult> afterPartResults,
            List<DiagnosticAnswer> mockAnswers,
            List<Question> examQuestions,
            List<PartDiagnosticResult> beforePartResults,
            List<AbilityEvaluationRule> abilityRules,
            Map<Long, TargetPartThreshold> thresholdByPartId,
            Map<Integer, ToeicScoreConversion> conversionMap,
            TargetProfile targetProfile
    );
}
