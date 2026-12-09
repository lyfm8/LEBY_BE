package com.example.be.service.examination.util;

import com.example.be.entity.setting.ToeicScoreConversion;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test cho {@link ToeicScoreCalculator}:
 * xác minh cơ chế tra bảng ETS dùng chung (Diagnostic & Mock Exam), làm tròn bội số 5 cho từng kỹ năng
 * trong {@code [5, 495]} và tổng điểm TOEIC trong {@code [10, 990]}.
 */
class ToeicScoreCalculatorTest {

    private final ToeicScoreCalculator calculator = new ToeicScoreCalculator();

    @Test
    void resolveSectionScore_roundsOddConversionTableValuesToMultiplesOf5AndPreservesStandardValues() {
        Map<Integer, ToeicScoreConversion> table = ToeicScoreCalculator.toConversionMap(List.of(
                createConversion(0, 5, 5),
                createConversion(1, 9, 8),
                createConversion(2, 13, 11),
                createConversion(46, 226, 200),
                createConversion(50, 250, 220),
                createConversion(71, 375, 326),
                createConversion(91, 473, 446),
                createConversion(100, 495, 495)
        ));

        // Giữ nguyên các mốc đã chia hết cho 5
        assertThat(calculator.resolveSectionScore(0, 100, true, table)).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(0, 100, false, table)).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(50, 100, true, table)).isEqualTo(250);
        assertThat(calculator.resolveSectionScore(50, 100, false, table)).isEqualTo(220);
        assertThat(calculator.resolveSectionScore(100, 100, true, table)).isEqualTo(495);

        // Tự động làm tròn các mốc lẻ trong DB về bội số 5 gần nhất (không cần sửa DB)
        assertThat(calculator.resolveSectionScore(1, 100, true, table)).isEqualTo(10);   // 9 -> 10
        assertThat(calculator.resolveSectionScore(1, 100, false, table)).isEqualTo(10);  // 8 -> 10
        assertThat(calculator.resolveSectionScore(2, 100, true, table)).isEqualTo(15);   // 13 -> 15
        assertThat(calculator.resolveSectionScore(2, 100, false, table)).isEqualTo(10);  // 11 -> 10
        assertThat(calculator.resolveSectionScore(46, 100, true, table)).isEqualTo(225); // 226 -> 225
        assertThat(calculator.resolveSectionScore(71, 100, false, table)).isEqualTo(325); // 326 -> 325
        assertThat(calculator.resolveSectionScore(91, 100, true, table)).isEqualTo(475); // 473 -> 475
        assertThat(calculator.resolveSectionScore(91, 100, false, table)).isEqualTo(445); // 446 -> 445

        // Quy đổi đề Diagnostic (số câu khác 100, VD: 25/50 = 50%) dùng chung bảng ETS
        int diagListening = calculator.resolveSectionScore(25, 50, true, table);
        int diagReading = calculator.resolveSectionScore(25, 50, false, table);
        assertThat(diagListening).isEqualTo(250);
        assertThat(diagReading).isEqualTo(220);
        assertThat(calculator.calculateTotalScore(diagListening, diagReading)).isEqualTo(470);
    }

    @Test
    void resolveSectionScore_whenTableEmptyOrNoQuestions_fallsBackCleanlyWithin5To495() {
        assertThat(calculator.resolveSectionScore(0, 0, true, Collections.emptyMap())).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(0, 50, true, Collections.emptyMap())).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(-3, 50, false, null)).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(1, 200, true, Collections.emptyMap())).isEqualTo(5);
        assertThat(calculator.resolveSectionScore(25, 50, true, Collections.emptyMap())).isEqualTo(250);
        assertThat(calculator.resolveSectionScore(50, 50, false, Collections.emptyMap())).isEqualTo(495);

        for (int correct = 0; correct <= 100; correct++) {
            int score = calculator.resolveSectionScore(correct, 100, true, Collections.emptyMap());
            assertThat(score).isBetween(5, 495);
            assertThat(score % 5).isZero();
        }
    }

    @Test
    void calculateTotalScore_roundsAndClampsSectionsWithin10To990() {
        assertThat(calculator.calculateTotalScore(5, 5)).isEqualTo(10);
        assertThat(calculator.calculateTotalScore(0, 0)).isEqualTo(10);
        assertThat(calculator.calculateTotalScore(226, 326)).isEqualTo(550); // 225 + 325
        assertThat(calculator.calculateTotalScore(495, 5)).isEqualTo(500);
        assertThat(calculator.calculateTotalScore(495, 495)).isEqualTo(990);
        assertThat(calculator.calculateTotalScore(600, 600)).isEqualTo(990);
    }

    @Test
    void toConversionMap_handlesNullAndEmptyInputsSafely() {
        assertThat(ToeicScoreCalculator.toConversionMap(null)).isEmpty();
        assertThat(ToeicScoreCalculator.toConversionMap(Collections.emptyList())).isEmpty();
    }

    private ToeicScoreConversion createConversion(int correctCount, int listeningScore, int readingScore) {
        ToeicScoreConversion conv = new ToeicScoreConversion();
        conv.setCorrectCount(correctCount);
        conv.setListeningScore(listeningScore);
        conv.setReadingScore(readingScore);
        return conv;
    }
}
