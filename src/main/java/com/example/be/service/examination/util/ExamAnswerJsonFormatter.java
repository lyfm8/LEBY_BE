package com.example.be.service.examination.util;

/**
 * Tiện ích chuẩn hóa định dạng JSON lưu đáp án học viên chọn xuống DB
 * ({@code {"selected":"A"}}), dùng chung cho Diagnostic, Module Test và Mock Exam.
 */
public final class ExamAnswerJsonFormatter {

    private static final String SELECTED_JSON_PREFIX = "{\"selected\":\"";
    private static final String SELECTED_JSON_SUFFIX = "\"}";

    private ExamAnswerJsonFormatter() {
    }

    /**
     * Đóng gói ký hiệu phương án học viên chọn (VD: {@code "A"}) sang chuỗi JSON chuẩn lưu DB.
     *
     * @param optionKey Ký hiệu phương án đã chuẩn hóa (có thể {@code null} hoặc rỗng nếu bỏ trống)
     * @return Chuỗi JSON dạng {@code {"selected":"A"}}, hoặc {@code null} nếu học viên không chọn
     */
    public static String toSelectedAnswerJson(String optionKey) {
        if (optionKey == null || optionKey.isBlank()) {
            return null;
        }
        return SELECTED_JSON_PREFIX + optionKey.trim() + SELECTED_JSON_SUFFIX;
    }
}
