package com.example.be.service.examination.util;

import com.example.be.entity.content.Part;
import com.example.be.enums.ability.ESection;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tiện ích chuẩn hóa thông tin Phần thi TOEIC (Part 1 - Part 7) và nhóm kỹ năng
 * Listening (Part 1 - 4) / Reading (Part 5 - 7), dùng chung cho các luồng thi,
 * chấm điểm, báo cáo, sổ tay lỗi sai, dashboard và quản trị người dùng.
 */
public final class ToeicPartResolver {

    public static final int LISTENING_PART_MIN = 1;
    public static final int LISTENING_PART_MAX = 4;
    public static final int DEFAULT_PART_NO = 1;

    private static final Pattern PART_NUMBER_PATTERN = Pattern.compile("Part\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PURE_DIGITS_PATTERN = Pattern.compile("^\\d+$");

    private ToeicPartResolver() {
    }

    /**
     * Suy luận số thứ tự Phần thi TOEIC (1..7) từ tên Part hoặc ID dự phòng.
     *
     * @param part Thực thể Part (có thể {@code null})
     * @return Số thứ tự Part, mặc định {@value #DEFAULT_PART_NO} nếu không xác định được
     */
    public static int resolvePartNumber(Part part) {
        if (part == null) {
            return DEFAULT_PART_NO;
        }
        return resolvePartNumber(part.getName(), part.getId());
    }

    /**
     * Suy luận số thứ tự Phần thi TOEIC (1..7) từ chuỗi tên Part hoặc ID dự phòng.
     *
     * @param partName       Tên Part (VD: {@code "Part 5: Incomplete Sentences"})
     * @param fallbackPartId ID dự phòng của Part khi tên không chứa số Part
     * @return Số thứ tự Part, mặc định {@value #DEFAULT_PART_NO} nếu không xác định được
     */
    public static int resolvePartNumber(String partName, Long fallbackPartId) {
        Integer parsed = extractPartNumberFromName(partName);
        if (parsed != null) {
            return parsed;
        }
        return fallbackPartId != null ? fallbackPartId.intValue() : DEFAULT_PART_NO;
    }

    /**
     * Kiểm tra số thứ tự Part có thuộc kỹ năng Nghe (Part 1 - Part 4) hay không.
     *
     * @param partNo Số thứ tự Part (1..7)
     * @return {@code true} nếu là Part 1 - 4 (Listening), ngược lại {@code false}
     */
    public static boolean isListeningPart(int partNo) {
        return partNo >= LISTENING_PART_MIN && partNo <= LISTENING_PART_MAX;
    }

    /**
     * Xác định phần thi có thuộc kỹ năng Nghe (Listening: Part 1 - 4) hay không.
     * Ưu tiên đọc từ {@code sectionObj} ({@link ESection} hoặc chuỗi {@code "LISTENING"}/{@code "READING"}),
     * sau đó suy luận từ tên Part và cuối cùng dự phòng bằng {@code fallbackPartId}.
     *
     * @param sectionObj     Giá trị section (có thể là {@link ESection}, {@link String} hoặc {@code null})
     * @param partNameObj    Tên Part (có thể là {@link String} hoặc {@code null})
     * @param fallbackPartId ID dự phòng của Part khi thiếu cả section lẫn tên Part (có thể {@code null})
     * @return {@code true} nếu thuộc kỹ năng Listening, {@code false} nếu là Reading hoặc không xác định được
     */
    public static boolean isListeningSection(Object sectionObj, Object partNameObj, Long fallbackPartId) {
        if (sectionObj instanceof ESection section) {
            return section == ESection.LISTENING;
        }
        if (sectionObj != null) {
            String sectionText = sectionObj.toString().trim();
            if (!sectionText.isEmpty()) {
                return ESection.LISTENING.name().equalsIgnoreCase(sectionText);
            }
        }
        if (partNameObj != null) {
            Integer partNo = extractPartNumberFromName(partNameObj.toString());
            if (partNo != null) {
                return isListeningPart(partNo);
            }
        }
        return fallbackPartId != null && isListeningPart(fallbackPartId.intValue());
    }

    /**
     * Phiên bản rút gọn của {@link #isListeningSection(Object, Object, Long)} khi không có {@code fallbackPartId}.
     */
    public static boolean isListeningSection(Object sectionObj, Object partNameObj) {
        return isListeningSection(sectionObj, partNameObj, null);
    }

    private static Integer extractPartNumberFromName(String partName) {
        if (partName == null || partName.isBlank()) {
            return null;
        }
        String trimmed = partName.trim();
        Matcher matcher = PART_NUMBER_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            return parseIntSafely(matcher.group(1));
        }
        if (PURE_DIGITS_PATTERN.matcher(trimmed).matches()) {
            return parseIntSafely(trimmed);
        }
        return null;
    }

    private static Integer parseIntSafely(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
