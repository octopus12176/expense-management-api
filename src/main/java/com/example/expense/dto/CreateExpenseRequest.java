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

    @NotNull(message = "Amount must not be null")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @DecimalMax(value = "999999999.99", message = "Amount must not exceed 999999999.99")
    private BigDecimal amount;

    @NotNull(message = "Category must not be null")
    @Size(min = 1, max = 64, message = "Category must be between 1 and 64 characters")
    private String category;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;
}
