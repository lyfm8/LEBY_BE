package com.example.be.service.content.util;

import com.example.be.entity.content.LearningPath;
import com.example.be.entity.content.LearningPathItem;
import com.example.be.entity.content.Module;
import com.example.be.enums.content.ELearningPathStatus;
import com.example.be.enums.content.ELessonStatus;
import com.example.be.enums.content.EModuleStatus;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.repository.content.LearningPathItemRepository;
import com.example.be.repository.content.LearningPathRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Resolver dùng chung thuộc domain {@code content} để truy tìm lộ trình học hiện hành của học viên
 * và xác thực quyền vào học / luyện tập mô-đun theo quy tắc tuần tự BR10 & chế độ Học tự do (UC11, UC12).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LearningPathAccessResolver {

    private static final List<ELearningPathStatus> CURRENT_PATH_STATUSES = List.of(
            ELearningPathStatus.ACTIVE,
            ELearningPathStatus.COMPLETED
    );

    private final LearningPathRepository learningPathRepository;
    private final LearningPathItemRepository learningPathItemRepository;

    /**
     * Tìm lộ trình học hiện hành của học viên: ưu tiên lộ trình đang {@code ACTIVE},
     * nếu không có thì lấy lộ trình {@code COMPLETED} mới nhất.
     *
     * @param userId ID học viên
     * @return {@link Optional} chứa {@link LearningPath} nếu học viên đã có lộ trình
     */
    public Optional<LearningPath> findCurrentLearningPath(Long userId) {
        List<LearningPath> candidates = learningPathRepository
                .findByUserIdAndStatusInOrderByVersionDescCreatedAtDesc(userId, CURRENT_PATH_STATUSES);

        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }

        return candidates.stream()
                .filter(path -> path.getStatus() == ELearningPathStatus.ACTIVE)
                .findFirst()
                .or(() -> Optional.of(candidates.get(0)));
    }

    /**
     * Bắt buộc lấy lộ trình học hiện hành của học viên; ném {@link ErrorCode#DIAGNOSTIC_NOT_COMPLETED}
     * nếu học viên chưa hoàn thành chẩn đoán để sinh lộ trình.
     *
     * @param userId ID học viên
     * @return {@link LearningPath} hiện hành
     */
    public LearningPath requireCurrentLearningPath(Long userId) {
        return findCurrentLearningPath(userId)
                .orElseThrow(() -> new BaseException(
                        ErrorCode.DIAGNOSTIC_NOT_COMPLETED,
                        "Bạn cần hoàn thành bài kiểm tra chẩn đoán trước khi truy cập nội dung học tập"
                ));
    }

    /**
     * Xác thực quyền vào học / luyện tập (UC11, UC12) cho cả mô-đun trong lộ trình lẫn chế độ Học tự do (UC17 Catalog):
     * - Bắt buộc học viên đã hoàn thành chẩn đoán và có lộ trình hiện hành.
     * - Nếu mô-đun nằm trong lộ trình cá nhân: chặn cứng trạng thái LOCKED theo BR10 và trả về {@link LearningPathItem}.
     * - Nếu mô-đun nằm ngoài lộ trình: chỉ cho phép truy cập chế độ Học tự do (trả {@code null}) khi mô-đun đã PUBLISHED.
     *
     * @param userId ID học viên đang đăng nhập
     * @param module Thực thể mô-đun cần truy cập
     * @return {@link LearningPathItem} nếu thuộc lộ trình, hoặc {@code null} nếu là mô-đun Học tự do
     */
    public LearningPathItem requireAccessibleModuleForStudy(Long userId, Module module) {
        if (module == null || module.getId() == null) {
            throw new BaseException(
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Nội dung mô-đun không tồn tại hoặc đã được gỡ bỏ"
            );
        }

        LearningPath learningPath = requireCurrentLearningPath(userId);
        Optional<LearningPathItem> pathItemOpt = learningPathItemRepository
                .findByLearningPathIdAndModuleIdWithDetails(learningPath.getId(), module.getId());

        if (pathItemOpt.isEmpty()) {
            if (module.getStatus() != EModuleStatus.PUBLISHED) {
                throw new BaseException(
                        ErrorCode.RESOURCE_NOT_FOUND,
                        "Bài học thuộc mô-đun hiện chưa được xuất bản"
                );
            }
            return null;
        }

        LearningPathItem pathItem = pathItemOpt.get();
        if (pathItem.getStatus() == ELessonStatus.LOCKED) {
            log.warn("[BR10] Học viên userId={} cố truy cập moduleId={} đang bị khóa", userId, module.getId());
            throw new BaseException(
                    ErrorCode.CONTENT_LOCKED,
                    "Mô-đun đang bị khóa. Bạn phải hoàn thành các mô-đun phía trước"
            );
        }

        return pathItem;
    }
}
