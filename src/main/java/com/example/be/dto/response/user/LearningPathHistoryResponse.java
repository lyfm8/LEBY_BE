package com.example.be.dto.response.user;

import com.example.be.enums.content.ELearningPathStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO biểu diễn một phiên bản lộ trình học tập trong lịch sử của học viên (UC15).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningPathHistoryResponse {

    private Long id;
    private Integer version;
    private ELearningPathStatus status;
    private Integer targetTotalScore;
    private String targetDescription;
    private Integer totalModules;
    private Integer completedModules;
    private Integer progressPercent;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<LearningPathHistoryItemDto> items;
}
