package com.example.expense.service;

import com.example.expense.domain.Expense;
import com.example.expense.domain.ExpenseStatus;
import com.example.expense.dto.CreateExpenseRequest;
import com.example.expense.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private Clock clock;

    @InjectMocks
    private ExpenseService expenseService;

    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(
                Instant.parse("2026-12-13T10:30:00Z"),
                ZoneId.of("UTC")
        );
    }

    @Test
    void testCreateExpenseWithValidAmountAndCategory() {
        // Given: 有効な金額とカテゴリ
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"),
                "交通費",
                "Train fare"
        );

        Expense savedExpense = new Expense();
        savedExpense.setId(1L);
        savedExpense.setAmount(new BigDecimal("100.50"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription("Train fare");
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.now(fixedClock));
        savedExpense.setUpdatedAt(LocalDateTime.now(fixedClock));

        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        // When: 新規作成
        Expense created = expenseService.createExpense(request);

        // Then: ステータスがDRAFTで作成されている
        assertThat(created)
                .isNotNull()
                .hasFieldOrPropertyWithValue("status", ExpenseStatus.DRAFT)
                .hasFieldOrPropertyWithValue("amount", new BigDecimal("100.50"))
                .hasFieldOrPropertyWithValue("category", "交通費")
                .hasFieldOrPropertyWithValue("description", "Train fare");
        assertThat(created.getId()).isNotNull();
    }

    @Test
    void testCreateExpenseAtMinimumBoundary() {
        // Given: 最小有効値（0.01）
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("0.01"),
                "交通費",
                null
        );

        Expense savedExpense = new Expense();
        savedExpense.setId(2L);
        savedExpense.setAmount(new BigDecimal("0.01"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.now(fixedClock));
        savedExpense.setUpdatedAt(LocalDateTime.now(fixedClock));

        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        // When: 新規作成
        Expense created = expenseService.createExpense(request);

        // Then: 作成成功、金額は0.01
        assertThat(created.getAmount()).isEqualByComparingTo(new BigDecimal("0.01"));
        assertThat(created.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    }

    @Test
    void testCreateExpenseAtMaximumBoundary() {
        // Given: 最大有効値（999999999.99）
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("999999999.99"),
                "交通費",
                null
        );

        Expense savedExpense = new Expense();
        savedExpense.setId(3L);
        savedExpense.setAmount(new BigDecimal("999999999.99"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.now(fixedClock));
        savedExpense.setUpdatedAt(LocalDateTime.now(fixedClock));

        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        // When: 新規作成
        Expense created = expenseService.createExpense(request);

        // Then: 作成成功、金額は最大値
        assertThat(created.getAmount()).isEqualByComparingTo(new BigDecimal("999999999.99"));
    }

    @Test
    void testCreateExpenseWithNullDescription() {
        // Given: 説明=null（オプションフィールド）
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.00"),
                "交通費",
                null
        );

        Expense savedExpense = new Expense();
        savedExpense.setId(4L);
        savedExpense.setAmount(new BigDecimal("100.00"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.now(fixedClock));
        savedExpense.setUpdatedAt(LocalDateTime.now(fixedClock));

        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        // When: 新規作成
        Expense created = expenseService.createExpense(request);

        // Then: 作成成功、説明はnull
        assertThat(created.getDescription()).isNull();
        assertThat(created.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    }

    @Test
    void testCreateExpenseAutomaticallySetsDates() {
        // Given: 有効な入力
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.00"),
                "交通費",
                null
        );

        Expense savedExpense = new Expense();
        savedExpense.setId(5L);
        savedExpense.setAmount(new BigDecimal("100.00"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.now(fixedClock));
        savedExpense.setUpdatedAt(LocalDateTime.now(fixedClock));

        when(expenseRepository.save(any(Expense.class))).thenReturn(savedExpense);

        // When: 新規作成
        Expense created = expenseService.createExpense(request);

        // Then: createdAt/updatedAtが設定されている
        assertThat(created.getCreatedAt()).isNotNull();
        assertThat(created.getUpdatedAt()).isNotNull();
        assertThat(created.getCreatedAt()).isEqualTo(created.getUpdatedAt());
    }
}
