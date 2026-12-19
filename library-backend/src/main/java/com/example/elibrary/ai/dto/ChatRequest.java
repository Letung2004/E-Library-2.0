package com.example.elibrary.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class ChatRequest {

    @NotBlank(message = "Câu hỏi không được để trống")
    @Size(max = 2000, message = "Câu hỏi không được vượt quá 2000 ký tự")
    private String question;

    @Min(value = 1, message = "Số lượng đoạn trích tham chiếu tối thiểu là 1")
    @Max(value = 10, message = "Số lượng đoạn trích tham chiếu tối đa là 10")
    private Integer topK;
}
