package com.example.be.dto.request.ability;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AbilityRequest {

    @NotBlank(message = "Tên năng lực không được để trống")
    @Size(min = 2, max = 150, message = "Tên năng lực phải từ 2 đến 150 ký tự")
    private String name;

    @NotBlank(message = "Mô tả năng lực không được để trống")
    @Size(max = 200, message = "Mô tả năng lực không được vượt quá 200 ký tự")
    private String description;
}
