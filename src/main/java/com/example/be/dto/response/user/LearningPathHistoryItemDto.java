package com.example.be.dto.response.user;

import com.example.be.enums.content.ELessonStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO biểu diễn trạng thái của một chặng mô-đun bên trong lịch sử lộ trình học tập (UC15).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningPathHistoryItemDto {

    private Long moduleId;
    private String moduleTitle;
    private String partName;
    private Integer orderNo;
    private ELessonStatus status;
    private Integer progressPercent;
    private Boolean isPassed;
    private String reason;
}
