package com.example.expense.service;

import com.example.expense.domain.Expense;
import com.example.expense.domain.ExpenseStatus;
import com.example.expense.dto.CreateExpenseRequest;
import com.example.expense.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-13T10:30:00Z"), ZoneOffset.UTC);

    @Mock
    private ExpenseRepository expenseRepository;

    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseService(expenseRepository, FIXED_CLOCK);
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Expense createAndCaptureSaved(CreateExpenseRequest request) {
        expenseService.createExpense(request);
        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void testCreateExpenseCopiesRequestValues() {
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"), "交通費", "Train fare");

        Expense saved = createAndCaptureSaved(request);

        assertThat(saved.getAmount()).isEqualTo(new BigDecimal("100.50"));
        assertThat(saved.getCategory()).isEqualTo("交通費");
        assertThat(saved.getDescription()).isEqualTo("Train fare");
    }

    @ParameterizedTest
    @CsvSource({
            "100.124, 100.12",
            "100.126, 100.13",
            "100.125, 100.12",
            "100.135, 100.14",
            "100.5,   100.50"
    })
    void testCreateExpenseRoundsAmountWithHalfEven(String input, String expected) {
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal(input), "交通費", null);

        Expense saved = createAndCaptureSaved(request);

        assertThat(saved.getAmount()).isEqualTo(new BigDecimal(expected));
    }

    @Test
    void testCreateExpenseSetsDraftStatus() {
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"), "交通費", null);

        Expense saved = createAndCaptureSaved(request);

        assertThat(saved.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    }

    @Test
    void testCreateExpenseSetsTimestampsFromClock() {
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"), "交通費", null);

        Expense saved = createAndCaptureSaved(request);

        LocalDateTime expected = LocalDateTime.of(2026, 12, 13, 10, 30);
        assertThat(saved.getCreatedAt()).isEqualTo(expected);
        assertThat(saved.getUpdatedAt()).isEqualTo(expected);
    }

    @Test
    void testCreateExpenseTruncatesTimestampsToSeconds() {
        Clock clockWithFraction =
                Clock.fixed(Instant.parse("2026-12-13T10:30:00.123456Z"), ZoneOffset.UTC);
        expenseService = new ExpenseService(expenseRepository, clockWithFraction);
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"), "交通費", null);

        Expense saved = createAndCaptureSaved(request);

        LocalDateTime expected = LocalDateTime.of(2026, 12, 13, 10, 30, 0);
        assertThat(saved.getCreatedAt()).isEqualTo(expected);
        assertThat(saved.getUpdatedAt()).isEqualTo(expected);
    }

    @Test
    void testCreateExpenseKeepsNullDescription() {
        CreateExpenseRequest request = new CreateExpenseRequest(
                new BigDecimal("100.50"), "交通費", null);

        Expense saved = createAndCaptureSaved(request);

        assertThat(saved.getDescription()).isNull();
    }
}
