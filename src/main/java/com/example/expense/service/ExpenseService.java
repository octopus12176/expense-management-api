package com.example.expense.service;

import com.example.expense.domain.Expense;
import com.example.expense.dto.CreateExpenseRequest;
import com.example.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final Clock clock;

    @Transactional
    public Expense createExpense(CreateExpenseRequest request) {
        Expense expense = new Expense();
        expense.setAmount(request.getAmount());
        expense.setCategory(request.getCategory());
        expense.setDescription(request.getDescription());
        expense.setCreatedAt(LocalDateTime.now(clock));
        expense.setUpdatedAt(LocalDateTime.now(clock));

        return expenseRepository.save(expense);
    }
}
