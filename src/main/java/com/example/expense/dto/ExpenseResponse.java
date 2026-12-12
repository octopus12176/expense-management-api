package com.example.expense.dto;

import com.example.expense.domain.Expense;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseResponse {

    private Long id;
    private String amount;
    private String category;
    private String description;
    private String status;
    private String createdAt;
    private String updatedAt;

    public static ExpenseResponse from(Expense expense) {
        ExpenseResponse response = new ExpenseResponse();
        response.setId(expense.getId());
        response.setAmount(expense.getAmount().toPlainString());
        response.setCategory(expense.getCategory());
        response.setDescription(expense.getDescription());
        response.setStatus(expense.getStatus().name());
        response.setCreatedAt(expense.getCreatedAt().toString());
        response.setUpdatedAt(expense.getUpdatedAt().toString());
        return response;
    }
}
