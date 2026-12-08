package com.example.be.dto.request.setting;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTargetPartThresholdRequest {

    @NotNull(message = "Mục tiêu điểm số không được để trống")
    private Long targetProfileId;

    @NotNull(message = "Phần thi không được để trống")
    private Long partId;

    @NotNull(message = "Ngưỡng đạt chuẩn không được để trống")
    @DecimalMin(value = "0.0", message = "Ngưỡng đạt chuẩn phải nằm trong khoảng từ 0% đến 100%")
    @DecimalMax(value = "100.0", message = "Ngưỡng đạt chuẩn phải nằm trong khoảng từ 0% đến 100%")
    private Float passScore;

    @DecimalMin(value = "0.0", message = "Ngưỡng cận chuẩn phải nằm trong khoảng từ 0% đến 100%")
    @DecimalMax(value = "100.0", message = "Ngưỡng cận chuẩn phải nằm trong khoảng từ 0% đến 100%")
    private Float confirmingScore;

    @DecimalMin(value = "0.0", message = "Ngưỡng mất gốc phải nằm trong khoảng từ 0% đến 100%")
    @DecimalMax(value = "100.0", message = "Ngưỡng mất gốc phải nằm trong khoảng từ 0% đến 100%")
    private Float fullPartThreshold;
}
