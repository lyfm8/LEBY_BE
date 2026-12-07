package com.example.be.service.examination.util;

import com.example.be.entity.setting.ToeicScoreConversion;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bộ tính điểm quy đổi chuẩn ETS TOEIC dùng chung cho cả Chẩn đoán (Diagnostic) và Thi thử (Mock Exam).
 *
 * <p>Quy tắc chuẩn ETS:
 * <ul>
 *   <li>Mỗi kỹ năng (Listening / Reading): quy đổi tỷ lệ đúng về mốc {@code 0..100} để tra bảng
 *       {@link ToeicScoreConversion}, sau đó làm tròn về bội số của {@code 5} trong khoảng {@code [5, 495]}
 *       (tái tạo đúng bước nhảy {@code +0 / +5 / +10} của ETS mà không cần sửa dữ liệu bảng DB).</li>
 *   <li>Khi bảng quy đổi chưa được nạp (môi trường test / fallback): tự động nội suy tuyến tính trên {@code [5, 495]}.</li>
 *   <li>Tổng điểm TOEIC: luôn bằng {@code listeningScore + readingScore}, tự động nằm trong {@code [10, 990]}
 *       và chia hết cho {@code 5}.</li>
 * </ul>
 */
@Component
public class ToeicScoreCalculator {

    public static final int TOEIC_SECTION_MIN_SCORE = 5;
    public static final int TOEIC_SECTION_MAX_SCORE = 495;
    public static final int TOEIC_MIN_SCORE = TOEIC_SECTION_MIN_SCORE * 2;
    public static final int TOEIC_MAX_SCORE = TOEIC_SECTION_MAX_SCORE * 2;

    private static final int STANDARD_SECTION_QUESTIONS = 100;
    private static final int SCORE_ROUND_STEP = 5;

    /**
     * Lập chỉ mục danh sách {@link ToeicScoreConversion} theo {@code correctCount (0..100)} để tra cứu O(1).
     *
     * @param conversions Danh sách mốc quy đổi tải từ DB (có thể null hoặc rỗng)
     * @return Map ánh xạ {@code correctCount -> ToeicScoreConversion}
     */
    public static Map<Integer, ToeicScoreConversion> toConversionMap(List<ToeicScoreConversion> conversions) {
        if (conversions == null || conversions.isEmpty()) {
            return Collections.emptyMap();
        }
        return conversions.stream()
                .filter(c -> c != null && c.getCorrectCount() != null)
                .collect(Collectors.toMap(
                        ToeicScoreConversion::getCorrectCount,
                        c -> c,
                        (first, second) -> first
                ));
    }

    /**
     * Quy đổi số câu trả lời đúng của một kỹ năng (Listening hoặc Reading) sang thang điểm chuẩn ETS
     * {@code 5 - 495} (luôn chia hết cho 5). Dùng chung cho cả bài thi chẩn đoán (số câu linh hoạt)
     * lẫn bài thi thử 200 câu.
     *
     * @param correctCount   Số câu trả lời đúng trong kỹ năng
     * @param totalQuestions Tổng số câu hỏi của kỹ năng trong đề
     * @param isListening    {@code true} cho Listening, {@code false} cho Reading
     * @param conversionMap  Bảng ánh xạ {@code correctCount (0..100) -> ToeicScoreConversion}
     * @return Điểm quy đổi nằm trong {@code [5, 495]}, chia hết cho 5
     */
    public int resolveSectionScore(
            int correctCount,
            int totalQuestions,
            boolean isListening,
            Map<Integer, ToeicScoreConversion> conversionMap
    ) {
        if (totalQuestions <= 0) {
            return TOEIC_SECTION_MIN_SCORE;
        }
        // Quy đổi tỷ lệ câu đúng về mốc 0..100 chuẩn ETS khi đề có số câu khác 100 câu/kỹ năng (VD: đề Diagnostic)
        int lookupKey = (totalQuestions == STANDARD_SECTION_QUESTIONS)
                ? correctCount
                : Math.round((correctCount * (float) STANDARD_SECTION_QUESTIONS) / totalQuestions);
        lookupKey = Math.max(0, Math.min(STANDARD_SECTION_QUESTIONS, lookupKey));

        ToeicScoreConversion conversion = conversionMap != null ? conversionMap.get(lookupKey) : null;
        if (conversion != null) {
            Integer rawScore = isListening ? conversion.getListeningScore() : conversion.getReadingScore();
            if (rawScore != null) {
                return roundAndClampSectionScore(rawScore);
            }
        }

        return calculateLinearFallbackScore(correctCount, totalQuestions);
    }

    /**
     * Cộng điểm Listening và Reading (đã chuẩn hóa bội số 5 trong {@code [5, 495]}) để thu được
     * tổng điểm TOEIC chuẩn ETS {@code 10 - 990}.
     *
     * @param listeningScore Điểm kỹ năng Listening (5 - 495)
     * @param readingScore   Điểm kỹ năng Reading (5 - 495)
     * @return Tổng điểm TOEIC nằm trong {@code [10, 990]}, chia hết cho 5
     */
    public int calculateTotalScore(int listeningScore, int readingScore) {
        return roundAndClampSectionScore(listeningScore) + roundAndClampSectionScore(readingScore);
    }

    private int calculateLinearFallbackScore(int correctCount, int totalQuestions) {
        if (totalQuestions <= 0 || correctCount <= 0) {
            return TOEIC_SECTION_MIN_SCORE;
        }
        double ratio = Math.min(1.0, (double) correctCount / totalQuestions);
        double rawScore = TOEIC_SECTION_MIN_SCORE
                + ratio * (TOEIC_SECTION_MAX_SCORE - TOEIC_SECTION_MIN_SCORE);
        return roundAndClampSectionScore(rawScore);
    }

    private int roundAndClampSectionScore(double rawScore) {
        int rounded = (int) (Math.round(rawScore / SCORE_ROUND_STEP) * SCORE_ROUND_STEP);
        return Math.max(TOEIC_SECTION_MIN_SCORE, Math.min(TOEIC_SECTION_MAX_SCORE, rounded));
    }
}
