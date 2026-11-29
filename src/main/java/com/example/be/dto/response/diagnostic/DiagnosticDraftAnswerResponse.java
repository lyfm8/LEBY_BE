package com.example.be.dto.response.diagnostic;

import lombok.Builder;
import lombok.Getter;

/**
 * Đáp án nháp đã lưu trên máy chủ của một câu hỏi trong phiên làm bài chẩn đoán (UC06 - BR12).
 */
@Getter
@Builder
public class DiagnosticDraftAnswerResponse {

    /** ID câu hỏi trong đề thi chẩn đoán. */
    private Long questionId;
    /** Số thứ tự hiển thị của câu hỏi trong đề. */
    private Integer orderNo;
    /** Ký hiệu đáp án học viên đã chọn (A/B/C/D hoặc null nếu chưa chọn). */
    private String selectedOption;
    /** Cờ đánh dấu câu hỏi cần xem lại. */
    private Boolean isFlagged;
}
