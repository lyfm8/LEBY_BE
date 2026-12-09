package com.example.be.dto.request.content;

import com.example.be.enums.ability.ESection;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartRequest {

    @NotBlank(message = "Tên phần thi không được để trống")
    @Size(min = 2, max = 150, message = "Tên phần thi phải từ 2 đến 150 ký tự")
    private String name;

    private String description;

    @NotNull(message = "Kỹ năng không được để trống")
    private ESection sections;
}
