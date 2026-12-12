package com.example.expense.service;

import com.example.expense.domain.Expense;
import com.example.expense.dto.CreateExpenseRequest;
import com.example.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final Clock clock;

    @Transactional
    public Expense createExpense(CreateExpenseRequest request) {
        Expense expense = new Expense();
        expense.setAmount(roundAmount(request.getAmount()));
        expense.setCategory(request.getCategory());
        expense.setDescription(request.getDescription());
        LocalDateTime now = now();
        expense.setCreatedAt(now);
        expense.setUpdatedAt(now);

        return expenseRepository.save(expense);
    }

    // 要件定義3.2: 小数第3位以下は銀行丸め（HALF_EVEN）
    private static BigDecimal roundAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_EVEN);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
