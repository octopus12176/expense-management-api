package com.example.expense.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateExpenseRequest {

    @NotNull(message = "金額は必須です")
    @DecimalMin(value = "0.01", message = "金額は0より大きくしてください")
    @DecimalMax(value = "999999999.99", message = "金額は999,999,999.99を超えることはできません")
    private BigDecimal amount;

    @NotNull(message = "カテゴリは必須です")
    @Size(min = 1, max = 64, message = "カテゴリは1文字以上64文字以下である必要があります")
    private String category;

    @Size(max = 500, message = "説明は500文字以下である必要があります")
    private String description;
}
