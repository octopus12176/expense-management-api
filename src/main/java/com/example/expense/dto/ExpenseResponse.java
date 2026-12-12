package com.example.expense.dto;

import com.example.expense.domain.Expense;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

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
        response.setCreatedAt(toUtcString(expense.getCreatedAt()));
        response.setUpdatedAt(toUtcString(expense.getUpdatedAt()));
        return response;
    }

    // LocalDateTimeはUTCとして保持しているため、オフセットZを付けてISO 8601で出力する
    private static String toUtcString(LocalDateTime utcDateTime) {
        return utcDateTime.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }
}
