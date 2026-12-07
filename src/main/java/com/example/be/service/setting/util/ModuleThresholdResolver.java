package com.example.be.service.setting.util;

import com.example.be.entity.content.Module;
import com.example.be.entity.setting.ModuleTargetThreshold;
import com.example.be.repository.setting.ModuleTargetThresholdRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Resolver dùng chung thuộc domain {@code setting} để xác định các ngưỡng điều kiện của Mô-đun:
 * - Ngưỡng % hoàn thành bài giảng tối thiểu mở khóa Bài thi vượt ải (BR03).
 * - Điểm đỗ vượt ải theo mốc AIM hiệu lực của học viên (BR04).
 */
@Component
@RequiredArgsConstructor
public class ModuleThresholdResolver {

    public static final int DEFAULT_REQUIRED_COMPLETION_RATE = 80;
    public static final int DEFAULT_PASS_SCORE = 65;

    private final ModuleTargetThresholdRepository moduleTargetThresholdRepository;

    /**
     * Đọc động ngưỡng phần trăm bài giảng cần hoàn thành để mở khóa bài thi vượt ải (BR03).
     *
     * @param module Thực thể mô-đun (có thể null)
     * @return Ngưỡng phần trăm (mặc định {@value #DEFAULT_REQUIRED_COMPLETION_RATE})
     */
    public int resolveRequiredCompletionRate(Module module) {
        if (module != null && module.getRequiredCompletionRate() != null && module.getRequiredCompletionRate() > 0) {
            return module.getRequiredCompletionRate();
        }
        return DEFAULT_REQUIRED_COMPLETION_RATE;
    }

    /**
     * Đọc động điểm đỗ vượt ải theo AIM (BR04): ưu tiên ngưỡng tùy chỉnh theo cặp (module, targetProfile),
     * fallback sang {@code module.defaultPassScore} và cuối cùng là {@value #DEFAULT_PASS_SCORE}.
     *
     * @param module          Thực thể mô-đun
     * @param targetProfileId ID mục tiêu AIM hiệu lực (có thể null)
     * @return Điểm đỗ chuẩn (thang 100)
     */
    public int resolvePassScore(Module module, Long targetProfileId) {
        if (module == null) {
            return DEFAULT_PASS_SCORE;
        }
        if (targetProfileId != null && module.getId() != null) {
            Optional<ModuleTargetThreshold> thresholdOpt = moduleTargetThresholdRepository
                    .findByModuleIdAndTargetProfileId(module.getId(), targetProfileId);
            if (thresholdOpt.isPresent() && thresholdOpt.get().getPassScore() != null) {
                return thresholdOpt.get().getPassScore();
            }
        }
        return module.getDefaultPassScore() != null ? module.getDefaultPassScore() : DEFAULT_PASS_SCORE;
    }
}
