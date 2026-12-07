package com.example.be.service.examination.service;

import com.example.be.dto.response.diagnostic.DiagnosticResultDetailResponse;
import com.example.be.entity.ability.UserAbility;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.diagnostic.DiagnosticAnswer;
import com.example.be.entity.diagnostic.DiagnosticAttempt;
import com.example.be.entity.diagnostic.PartDiagnosticResult;
import com.example.be.entity.question.Question;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.setting.ToeicScoreConversion;
import com.example.be.entity.user.TargetProfile;

import java.util.List;
import java.util.Map;

/**
 * Service chuyên trách phân tích kết quả bài thi chẩn đoán (thống kê 7 Part, quy đổi điểm TOEIC,
 * đánh giá Ability theo quy tắc nghiệp vụ và tổng hợp khuyến nghị lộ trình — UC07).
 */
public interface DiagnosticReportAnalysisService {

    /**
     * Phân tích dữ liệu lượt thi chẩn đoán và kết xuất DTO {@link DiagnosticResultDetailResponse} hoàn chỉnh.
     *
     * @param attempt               Lượt thi chẩn đoán đã nộp
     * @param partResults           Danh sách kết quả 7 Part
     * @param answers               Danh sách câu trả lời của học viên trong lượt thi
     * @param examQuestions         Toàn bộ câu hỏi của đề thi (đã nạp Part và QuestionAbilities)
     * @param userAbilities         Snapshot năng lực UserAbility của học viên
     * @param abilityRules          Quy tắc đánh giá Ability cấu hình trong DB
     * @param targetProfile         Mục tiêu AIM gắn với lượt thi / người dùng
     * @param learningPath          Lộ trình học thích ứng sinh ra từ lượt thi này (có thể null)
     * @param conversionMap         Bảng quy đổi điểm chuẩn ETS theo số câu đúng {@code 0..100}
     * @param hasAnyReviewedAttempt Cờ xác định tài khoản đã từng mở xem đáp án Review hay chưa
     * @return Báo cáo kết quả chi tiết phục vụ UC07
     */
    DiagnosticResultDetailResponse buildDetailReport(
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
    );
}
