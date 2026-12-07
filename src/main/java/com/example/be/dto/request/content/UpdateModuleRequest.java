package com.example.be.dto.request.content;

import com.example.be.enums.content.EModuleStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO yêu cầu cập nhật thông tin Module học tập.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateModuleRequest {

    @NotBlank(message = "Tên mô-đun không được để trống")
    @Size(min = 2, max = 200, message = "Tên mô-đun phải từ 2 đến 200 ký tự")
    private String title;

    @NotBlank(message = "Loại mô-đun không được để trống")
    @Size(max = 100, message = "Loại mô-đun tối đa 100 ký tự")
    private String type;

    @NotNull(message = "Thứ tự hiển thị không được để trống")
    @Min(value = 1, message = "Thứ tự hiển thị phải lớn hơn hoặc bằng 1")
    private Integer sequence;

    @NotNull(message = "Trạng thái mô-đun không được để trống")
    private EModuleStatus status;

    @NotNull(message = "Điểm đỗ mặc định không được để trống")
    @Min(value = 50, message = "Điểm đỗ mặc định tối thiểu là 50")
    @Max(value = 100, message = "Điểm đỗ mặc định tối đa là 100")
    private Integer defaultPassScore;

    @NotNull(message = "Tỷ lệ hoàn thành không được để trống")
    @Min(value = 50, message = "Tỷ lệ hoàn thành tối thiểu là 50%")
    @Max(value = 100, message = "Tỷ lệ hoàn thành tối đa là 100%")
    private Integer requiredCompletionRate;

    private Long partId;

    @NotEmpty(message = "Vui lòng chọn ít nhất một năng lực mục tiêu")
    private List<Long> abilityIds;

    private String descriptions;
}

