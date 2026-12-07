package com.example.be.service.user.service;

import com.example.be.dto.request.user.ChangePasswordRequest;
import com.example.be.dto.request.user.UpdateProfileRequest;
import com.example.be.dto.response.user.LearningPathHistoryResponse;
import com.example.be.dto.response.user.ProfileResponse;

import java.util.List;

/**
 * Service xử lý toàn bộ nghiệp vụ liên quan đến hồ sơ cá nhân và ma trận năng lực của người dùng (UC15 & UC16).
 */
public interface ProfileService {

    /**
     * Lấy toàn bộ thông tin hồ sơ cá nhân, mục tiêu AIM và ma trận năng lực của người dùng hiện tại (UC15).
     *
     * @param userId ID định danh của người dùng (lấy từ JWT token context)
     * @return ProfileResponse DTO tổng hợp thông tin cá nhân, mục tiêu và danh sách kỹ năng
     */
    ProfileResponse getProfile(Long userId);

    /**
     * Lấy lịch sử toàn bộ các phiên bản lộ trình học tập (ACTIVE, COMPLETED, ARCHIVED) của người dùng (UC15).
     *
     * @param userId ID định danh của người dùng (lấy từ JWT token context)
     * @return Danh sách LearningPathHistoryResponse sắp xếp từ mới nhất đến cũ nhất
     */
    List<LearningPathHistoryResponse> getLearningPathHistory(Long userId);

    /**
     * Cập nhật thông tin hồ sơ cá nhân: Họ tên, ngày sinh, avatar, kiểu người học (UC16).
     *
     * @param userId ID định danh của người dùng
     * @param request DTO chứa các thông tin cập nhật mới
     * @return ProfileResponse Thông tin hồ sơ mới nhất sau khi cập nhật thành công
     */
    ProfileResponse updateProfile(Long userId, UpdateProfileRequest request);

    /**
     * Đổi mật khẩu tài khoản người dùng và vô hiệu hóa các phiên đăng nhập cũ (UC16).
     *
     * @param userId ID định danh của người dùng
     * @param request DTO chứa mật khẩu cũ, mật khẩu mới và xác nhận mật khẩu
     */
    void changePassword(Long userId, ChangePasswordRequest request);
}
