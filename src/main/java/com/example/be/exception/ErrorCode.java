package com.example.be.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Tập trung toàn bộ error code của hệ thống.
 *
 * Mỗi entry chứa:
 * - status: HTTP status trả về cho client.
 * - code:   Định danh lỗi duy nhất (dùng trong response JSON và logging).
 * - message: Thông báo mặc định. Có thể override khi throw BaseException.
 *
 * Cách dùng:
 * <pre>
 *     throw new BaseException(ErrorCode.RESOURCE_NOT_FOUND);
 *     throw new BaseException(ErrorCode.RESOURCE_NOT_FOUND, "User with id " + id + " was not found");
 * </pre>
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // -----------------------------------------------------------------------
    // 4xx - Client Errors
    // -----------------------------------------------------------------------

    /** HTTP 400 - Request không hợp lệ về mặt nghiệp vụ nhẹ. */
    BAD_REQUEST(
            HttpStatus.BAD_REQUEST,
            "BAD_REQUEST",
            "Bad request"
    ),

    /** HTTP 400 - Mã OTP không tồn tại trong Cache (chưa gửi hoặc đã hết hạn). */
    OTP_NOT_FOUND(
            HttpStatus.BAD_REQUEST,
            "OTP_NOT_FOUND",
            "OTP not found or has not been sent"
    ),

    /** HTTP 400 - Mã OTP đã hết hạn (quá 10 phút). */
    OTP_EXPIRED(
            HttpStatus.BAD_REQUEST,
            "OTP_EXPIRED",
            "OTP has expired"
    ),

    /** HTTP 400 - Mã OTP không chính xác. */
    OTP_INVALID(
            HttpStatus.BAD_REQUEST,
            "OTP_INVALID",
            "OTP is incorrect"
    ),

    /** HTTP 401 - Chưa xác thực, token không hợp lệ hoặc đã hết hạn. */
    UNAUTHORIZED(
            HttpStatus.UNAUTHORIZED,
            "UNAUTHORIZED",
            "Authentication required"
    ),

    /** HTTP 401 - Sai email hoặc mật khẩu khi đăng nhập. */
    INVALID_CREDENTIALS(
            HttpStatus.UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Invalid email or password"
    ),

    /** HTTP 401 - Access Token hoặc Refresh Token đã hết hạn. */
    TOKEN_EXPIRED(
            HttpStatus.UNAUTHORIZED,
            "TOKEN_EXPIRED",
            "Token has expired"
    ),

    /** HTTP 401 - Token bị giả mạo hoặc sai định dạng. */
    TOKEN_INVALID(
            HttpStatus.UNAUTHORIZED,
            "TOKEN_INVALID",
            "Token is invalid"
    ),

    /**
     * HTTP 401 - Token cũ sau khi user logout hoặc đổi mật khẩu.
     * tokenVersion trong token không khớp với tokenVersion hiện tại trong DB.
     */
    TOKEN_VERSION_MISMATCH(
            HttpStatus.UNAUTHORIZED,
            "TOKEN_VERSION_MISMATCH",
            "Session has been invalidated, please login again"
    ),

    /** HTTP 401 - Gọi /refresh nhưng không có Refresh Token Cookie. */
    REFRESH_TOKEN_MISSING(
            HttpStatus.UNAUTHORIZED,
            "REFRESH_TOKEN_MISSING",
            "Refresh token is missing"
    ),

    /** HTTP 403 - Đã xác thực nhưng không có quyền thực hiện hành động. */
    FORBIDDEN(
            HttpStatus.FORBIDDEN,
            "FORBIDDEN",
            "Access denied"
    ),

    /** HTTP 404 - Resource không tồn tại trong hệ thống. */
    RESOURCE_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "RESOURCE_NOT_FOUND",
            "Resource not found"
    ),

    /** HTTP 403 - Tài khoản đã bị khoá. */
    USER_IS_LOCKED(
            HttpStatus.FORBIDDEN,
            "USER_IS_LOCKED",
            "Tài khoản bạn đã bị khoá hãy liên hệ quản trị viên để khiếu nại!"
    ),

    /** HTTP 409 - Email đã tồn tại trong hệ thống. */
    EMAIL_ALREADY_EXISTS(
            HttpStatus.CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Email already exists"
    ),

    /** HTTP 404 - Không tìm thấy bản ghi media. */
    MEDIA_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "MEDIA_NOT_FOUND",
            "Bản ghi media không tồn tại trong hệ thống"
    ),

    /** HTTP 400 - Danh sách media chứa public_id bị trùng hoặc đã tồn tại. */
    MEDIA_DUPLICATE(
            HttpStatus.BAD_REQUEST,
            "MEDIA_DUPLICATE",
            "Public ID của media bị trùng lặp hoặc đã tồn tại"
    ),

    /** HTTP 404 - Không tìm thấy câu hỏi. */
    QUESTION_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "QUESTION_NOT_FOUND",
            "Không tìm thấy câu hỏi trong hệ thống"
    ),

    /** HTTP 409 - Câu hỏi đang được sử dụng trong đề thi, không thể xóa. */
    QUESTION_IN_USE(
            HttpStatus.CONFLICT,
            "QUESTION_IN_USE",
            "Câu hỏi này đang được sử dụng trong đề thi hoạt động. Bạn chỉ có thể chỉnh sửa nội dung hoặc tạm ẩn câu hỏi"
    ),

    /** HTTP 400 - Dữ liệu câu hỏi không hợp lệ hoặc thiếu phương án đúng. */
    QUESTION_INVALID(
            HttpStatus.BAD_REQUEST,
            "QUESTION_INVALID",
            "Vui lòng nhập nội dung câu hỏi và phương án đúng"
    ),

    /** HTTP 400 - Tệp tin đa phương tiện không hợp lệ cho loại câu hỏi hoặc section này. */
    QUESTION_MEDIA_INVALID(
            HttpStatus.BAD_REQUEST,
            "QUESTION_MEDIA_INVALID",
            "Tệp tin đa phương tiện đính kèm không hợp lệ"
    ),

    /** HTTP 500 - Cấu hình Cloudinary không hợp lệ hoặc thiếu thông tin. */
    MEDIA_CONFIG_INVALID(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "MEDIA_CONFIG_INVALID",
            "Cấu hình lưu trữ media chưa được thiết lập đầy đủ"
    ),

    // -----------------------------------------------------------------------
    // 422 - Business Rule Violations (LEBY-specific)
    // -----------------------------------------------------------------------

    /**
     * HTTP 422 - Level/Module chưa được unlock mà user cố truy cập.
     */
    CONTENT_LOCKED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "CONTENT_LOCKED",
            "Content is not yet unlocked"
    ),

    /**
     * HTTP 422 - User đã hoàn thành test, không thể làm lại.
     */
    TEST_ALREADY_COMPLETED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "TEST_ALREADY_COMPLETED",
            "Test has already been completed"
    ),

    /**
     * HTTP 422 - Chưa hoàn thành điều kiện tiên quyết (lesson, level).
     */
    PREREQUISITE_NOT_MET(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "PREREQUISITE_NOT_MET",
            "Prerequisites have not been met"
    ),

    /**
     * HTTP 422 - DiagnosticTest chưa được hoàn thành mà cố tạo LearningPath.
     */
    DIAGNOSTIC_NOT_COMPLETED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "DIAGNOSTIC_NOT_COMPLETED",
            "Diagnostic test must be completed first"
    ),

    /**
     * HTTP 404 - Không tìm thấy đề thi.
     */
    EXAM_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "EXAM_NOT_FOUND",
            "Không tìm thấy đề thi tương ứng"
    ),

    /**
     * HTTP 400 - Chưa có đề thi chẩn đoán nào được kích hoạt bởi Quản trị viên (UC06 - Luồng 2a).
     */
    EXAM_NOT_ACTIVE(
            HttpStatus.BAD_REQUEST,
            "EXAM_NOT_ACTIVE",
            "Đề thi chẩn đoán hiện đang được ban chuyên môn chuẩn bị. Vui lòng quay lại sau ít phút hoặc liên hệ quản trị viên"
    ),

    /**
     * HTTP 409 - Học viên đã hoàn thành bài thi chẩn đoán cho mục tiêu AIM hiện tại (UC06 - BR02, Luồng 1a).
     */
    DIAGNOSTIC_ALREADY_COMPLETED(
            HttpStatus.CONFLICT,
            "DIAGNOSTIC_ALREADY_COMPLETED",
            "Bạn đã hoàn thành bài thi chẩn đoán. Hệ thống tự động cập nhật lộ trình từ kết quả hiện có."
    ),

    /**
     * HTTP 409 - Học viên đã xem đáp án chi tiết (Review), không thể làm lại bài thi chẩn đoán.
     */
    DIAGNOSTIC_RETAKE_LOCKED_AFTER_REVIEW(
            HttpStatus.CONFLICT,
            "DIAGNOSTIC_RETAKE_LOCKED_AFTER_REVIEW",
            "Bạn đã xem đáp án chi tiết của bài thi chẩn đoán nên không thể làm lại bài thi."
    ),

    /**
     * HTTP 409 - Đề thi đã có lượt làm bài, không thể xóa hoặc sửa câu hỏi.
     */
    EXAM_IN_USE(
            HttpStatus.CONFLICT,
            "EXAM_IN_USE",
            "Đề thi đã có lượt làm bài, không thể xóa hoặc thay đổi câu hỏi"
    ),

    /**
     * HTTP 409 - Đề thi này đã ở trạng thái Active trước đó.
     */
    EXAM_ALREADY_ACTIVE(
            HttpStatus.CONFLICT,
            "EXAM_ALREADY_ACTIVE",
            "Đề thi này đã được kích hoạt trước đó"
    ),

    /**
     * HTTP 400 - Cơ cấu đề thi hoặc số lượng câu hỏi không khớp ma trận.
     */
    EXAM_INVALID_MATRIX(
            HttpStatus.BAD_REQUEST,
            "EXAM_INVALID_MATRIX",
            "Cơ cấu đề thi không thỏa mãn ma trận yêu cầu"
    ),

    /**
     * HTTP 400 - Đề chẩn đoán đầu vào chưa bao phủ toàn bộ Ability trong hệ thống.
     */
    DIAGNOSTIC_MISSING_ABILITIES(
            HttpStatus.BAD_REQUEST,
            "DIAGNOSTIC_MISSING_ABILITIES",
            "Đề thi chẩn đoán bắt buộc phải bao phủ toàn bộ các kỹ năng (Abilities) trong hệ thống"
    ),

    /**
     * HTTP 409 - Chỉ được có một đề chẩn đoán Active tại một thời điểm.
     */
    DIAGNOSTIC_ACTIVE_CONFLICT(
            HttpStatus.CONFLICT,
            "DIAGNOSTIC_ACTIVE_CONFLICT",
            "Chỉ được có một đề chẩn đoán Active tại một thời điểm"
    ),

    /**
     * HTTP 400 - Ngân hàng câu hỏi không đủ số lượng câu để tạo đề.
     */
    QUESTION_BANK_NOT_ENOUGH(
            HttpStatus.BAD_REQUEST,
            "QUESTION_BANK_NOT_ENOUGH",
            "Ngân hàng câu hỏi không đủ số lượng câu hỏi khả dụng theo yêu cầu"
    ),

    /**
     * HTTP 403 - Chỉ quản trị viên mới có quyền kích hoạt đề thi.
     */
    FORBIDDEN_ACTIVATE_EXAM(
            HttpStatus.FORBIDDEN,
            "FORBIDDEN_ACTIVATE_EXAM",
            "Chỉ Quản trị viên (Admin) mới có quyền kích hoạt hoặc lưu trữ đề thi"
    ),

    /**
     * HTTP 404 - Không tìm thấy lượt làm bài chẩn đoán.
     */
    DIAGNOSTIC_ATTEMPT_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "DIAGNOSTIC_ATTEMPT_NOT_FOUND",
            "Không tìm thấy lượt làm bài chẩn đoán"
    ),

    /**
     * HTTP 409 - Lượt thi đã được nộp trước đó, không thể nộp lại.
     */
    DIAGNOSTIC_ALREADY_SUBMITTED(
            HttpStatus.CONFLICT,
            "DIAGNOSTIC_ALREADY_SUBMITTED",
            "Lượt thi này đã được nộp hoặc đã hết hạn"
    ),

    /**
     * HTTP 404 - Không tìm thấy mục tiêu học tập (TargetProfile) trong hệ thống.
     */
    TARGET_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "TARGET_NOT_FOUND",
            "Mục tiêu học tập không tồn tại trong hệ thống"
    ),

    /**
     * HTTP 400 - Học viên chọn lại đúng mục tiêu AIM đang theo học hiện tại (UC05 - Luồng 3a).
     */
    TARGET_ALREADY_ACTIVE(
            HttpStatus.BAD_REQUEST,
            "TARGET_ALREADY_ACTIVE",
            "Bạn hiện đang học tập với mục tiêu này. Vui lòng chọn một mốc mục tiêu khác nếu muốn nâng cao điểm số"
    ),

    /**
     * HTTP 400 - Mục tiêu học tập đã bị tạm ẩn/ngừng kích hoạt.
     */
    TARGET_PROFILE_INACTIVE(
            HttpStatus.BAD_REQUEST,
            "TARGET_PROFILE_INACTIVE",
            "Mục tiêu học tập này hiện không khả dụng"
    ),

    /**
     * HTTP 409 - Học viên đang có phiên thi trực tuyến diễn ra khi Quản trị viên thao tác khóa tài khoản (UC A02 - Luồng 7d).
     */
    USER_IN_ACTIVE_EXAM(
            HttpStatus.CONFLICT,
            "USER_IN_ACTIVE_EXAM",
            "Học viên này đang có một phiên thi trực tuyến đang diễn ra. Việc khóa tài khoản sẽ thu hồi quyền làm bài ngay lập tức. Bạn có chắc chắn muốn tiếp tục?"
    ),

    /**
     * HTTP 409 - Một số câu hỏi trong bài thi vượt ải không thuộc năng lực đào tạo của mô-đun (UC A07 - Luồng 6b).
     */
    MODULE_TEST_ABILITY_MISMATCH(
            HttpStatus.CONFLICT,
            "MODULE_TEST_ABILITY_MISMATCH",
            "Một số câu hỏi được chọn không thuộc năng lực đào tạo của mô-đun này. Bạn có chắc chắn muốn đưa vào đề không?"
    ),

    /**
     * HTTP 400 - Bài thi vượt ải chưa được cấu hình đủ câu hỏi (UC13 Ngoại lệ 3a).
     */
    MODULE_TEST_NOT_CONFIGURED(
            HttpStatus.BAD_REQUEST,
            "MODULE_TEST_NOT_CONFIGURED",
            "Bài thi vượt ải của mô-đun đang trong quá trình chuẩn bị. Vui lòng quay lại sau"
    ),

    /**
     * HTTP 422 - Học viên chưa hoàn thành tỷ lệ bài giảng tối thiểu để mở khóa bài thi vượt ải (UC13 Ngoại lệ 2a / BR03).
     */
    MODULE_TEST_PREREQUISITE_NOT_MET(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "MODULE_TEST_PREREQUISITE_NOT_MET",
            "Bạn chưa đủ điều kiện thi vượt ải. Bạn cần hoàn thành thêm bài giảng video để mở khóa bài thi"
    ),

    /**
     * HTTP 404 - Không tìm thấy lượt làm bài thi vượt ải.
     */
    MODULE_TEST_ATTEMPT_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "MODULE_TEST_ATTEMPT_NOT_FOUND",
            "Không tìm thấy lượt làm bài thi vượt ải"
    ),

    /**
     * HTTP 409 - Lượt thi vượt ải đã được nộp hoặc hết hạn, không thể thao tác thêm.
     */
    MODULE_TEST_ALREADY_SUBMITTED(
            HttpStatus.CONFLICT,
            "MODULE_TEST_ALREADY_SUBMITTED",
            "Lượt thi vượt ải này đã được nộp hoặc đã hết hạn"
    ),

    /**
     * HTTP 403 - Học viên chưa đạt điểm đỗ bài thi vượt ải nên không được xem đáp án và lời giải chi tiết.
     */
    MODULE_TEST_REVIEW_LOCKED(
            HttpStatus.FORBIDDEN,
            "MODULE_TEST_REVIEW_LOCKED",
            "Bạn cần đạt điểm đỗ bài thi vượt ải trước khi xem đáp án và lời giải chi tiết"
    ),

    /**
     * HTTP 404 - Không tìm thấy bài tập thực hành trong mô-đun.
     */
    PRACTICE_LESSON_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "PRACTICE_LESSON_NOT_FOUND",
            "Không tìm thấy bài tập thực hành trong mô-đun"
    ),

    /**
     * HTTP 400 - Bài học yêu cầu không phải loại bài tập thực hành (PRACTICE).
     */
    INVALID_LESSON_TYPE(
            HttpStatus.BAD_REQUEST,
            "INVALID_LESSON_TYPE",
            "Bài học này không phải là bài tập thực hành"
    ),

    /**
     * HTTP 422 - Học viên chưa hoàn thành lộ trình học nên bị khóa đề thi đầu ra (UC17 Ngoại lệ 2a).
     */
    MOCK_EXAM_OUTPUT_LOCKED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "MOCK_EXAM_OUTPUT_LOCKED",
            "Bạn chưa hoàn thành xong lộ trình học nên chưa thể truy cập đề thi đầu ra"
    ),

    /**
     * HTTP 400 - Chưa có bộ đề thi thử 200 câu nào được kích hoạt (UC17 Ngoại lệ 3a).
     */
    MOCK_EXAM_NOT_ACTIVE(
            HttpStatus.BAD_REQUEST,
            "MOCK_EXAM_NOT_ACTIVE",
            "Đề thi thử tổng hợp đang được hội đồng chuyên môn chuẩn bị. Vui lòng quay lại sau"
    ),

    /**
     * HTTP 404 - Không tìm thấy lượt làm bài thi thử TOEIC.
     */
    MOCK_EXAM_ATTEMPT_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "MOCK_EXAM_ATTEMPT_NOT_FOUND",
            "Không tìm thấy lượt làm bài thi thử"
    ),

    /**
     * HTTP 409 - Lượt thi thử đã được nộp hoặc hết hạn, không thể thao tác thêm.
     */
    MOCK_EXAM_ALREADY_SUBMITTED(
            HttpStatus.CONFLICT,
            "MOCK_EXAM_ALREADY_SUBMITTED",
            "Lượt thi thử này đã được nộp hoặc đã hết hạn"
    ),

    /**
     * HTTP 422 - Học viên chưa hoàn thành bài thi thử 200 câu mà truy cập báo cáo đầu ra (UC18 Ngoại lệ 1b).
     */
    MOCK_EXAM_NOT_COMPLETED(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "MOCK_EXAM_NOT_COMPLETED",
            "Bạn chưa có kết quả thi thử nghiệm thu đầu ra. Hãy hoàn thành bài thi thử trước"
    ),

    /**
     * HTTP 403 - Học viên chưa đạt mục tiêu AIM ở bài thi đầu ra nên không được xem lời giải chi tiết.
     */
    MOCK_EXAM_REVIEW_LOCKED(
            HttpStatus.FORBIDDEN,
            "MOCK_EXAM_REVIEW_LOCKED",
            "Bạn chưa đạt mục tiêu AIM nên chưa thể xem đáp án và lời giải chi tiết cho bài thi đầu ra"
    ),

    /**
     * HTTP 500 - Gửi email thông báo cho người dùng thất bại.
     */
    MAIL_SEND_FAILED(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "MAIL_SEND_FAILED",
            "Không thể gửi email thông báo cho người dùng. Thao tác đã được hủy bỏ"
    );

    // -----------------------------------------------------------------------

    private final HttpStatus status;
    private final String code;
    private final String message;
}
