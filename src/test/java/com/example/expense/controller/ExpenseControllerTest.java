package com.example.expense.controller;

import com.example.expense.domain.Expense;
import com.example.expense.domain.ExpenseStatus;
import com.example.expense.dto.ExpenseResponse;
import com.example.expense.service.ExpenseService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {ExpenseController.class, ExceptionAdvice.class})
class ExpenseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ExpenseService expenseService;

    @Test
    void testCreateExpenseReturns201Created() throws Exception {
        // Given: 有効なリクエスト
        String requestBody = """
                {
                  "amount": "1500.50",
                  "category": "交通費",
                  "description": "Train to Tokyo"
                }
                """;

        Expense savedExpense = new Expense();
        savedExpense.setId(1L);
        savedExpense.setAmount(new BigDecimal("1500.50"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription("Train to Tokyo");
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated())
                // レスポンス形式確認
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                // 返却されたフィールド確認
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.amount").value("1500.50"))
                .andExpect(jsonPath("$.category").value("交通費"))
                .andExpect(jsonPath("$.description").value("Train to Tokyo"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void testCreateExpenseWithMissingAmount() throws Exception {
        // Given: 金額がない（必須エラー）
        String requestBody = """
                {
                  "category": "交通費"
                }
                """;

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // Problem Detail形式確認
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("不正なリクエスト"))
                .andExpect(jsonPath("$.detail").value(containsString("金額は必須です")))
                .andExpect(jsonPath("$.type").value("about:blank"));
    }

    @Test
    void testCreateExpenseWithZeroAmount() throws Exception {
        // Given: 金額が0（範囲外エラー）
        String requestBody = """
                {
                  "amount": "0",
                  "category": "交通費"
                }
                """;

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // エラーメッセージ確認
                .andExpect(jsonPath("$.detail").value(containsString("金額は0より大きくしてください")));
    }

    @Test
    void testCreateExpenseWithExceedingAmount() throws Exception {
        // Given: 金額が上限超過
        String requestBody = """
                {
                  "amount": "1000000000",
                  "category": "交通費"
                }
                """;

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // エラーメッセージ確認
                .andExpect(jsonPath("$.detail").value(containsString("999,999,999.99")));
    }

    @Test
    void testCreateExpenseWithEmptyCategory() throws Exception {
        // Given: カテゴリが空文字列
        String requestBody = """
                {
                  "amount": "100",
                  "category": ""
                }
                """;

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // エラーメッセージ確認
                .andExpect(jsonPath("$.detail").value(containsString("カテゴリ")));
    }

    @Test
    void testCreateExpenseWithMissingCategory() throws Exception {
        // Given: カテゴリがない（必須エラー）
        String requestBody = """
                {
                  "amount": "100"
                }
                """;

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // エラーメッセージ確認
                .andExpect(jsonPath("$.detail").value(containsString("カテゴリは必須です")));
    }

    @Test
    void testCreateExpenseWithValidMinimumAmount() throws Exception {
        // Given: 最小有効金額（0.01）
        String requestBody = """
                {
                  "amount": "0.01",
                  "category": "交通費"
                }
                """;

        Expense savedExpense = new Expense();
        savedExpense.setId(2L);
        savedExpense.setAmount(new BigDecimal("0.01"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated())
                // 返却されたフィールド確認
                .andExpect(jsonPath("$.amount").value("0.01"));
    }

    @Test
    void testCreateExpenseWithValidMaximumAmount() throws Exception {
        // Given: 最大有効金額（999999999.99）
        String requestBody = """
                {
                  "amount": "999999999.99",
                  "category": "交通費"
                }
                """;

        Expense savedExpense = new Expense();
        savedExpense.setId(3L);
        savedExpense.setAmount(new BigDecimal("999999999.99"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated())
                // 返却されたフィールド確認
                .andExpect(jsonPath("$.amount").value("999999999.99"));
    }

    @Test
    void testCreateExpenseWithValidMaximumCategoryLength() throws Exception {
        // Given: 最大64文字のカテゴリ
        String maxCategory = "a".repeat(64);
        String requestBody = String.format("""
                {
                  "amount": "100",
                  "category": "%s"
                }
                """, maxCategory);

        Expense savedExpense = new Expense();
        savedExpense.setId(4L);
        savedExpense.setAmount(new BigDecimal("100"));
        savedExpense.setCategory(maxCategory);
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated());
    }

    @Test
    void testCreateExpenseWithExceedingCategoryLength() throws Exception {
        // Given: 65文字のカテゴリ（超過）
        String exceedCategory = "a".repeat(65);
        String requestBody = String.format("""
                {
                  "amount": "100",
                  "category": "%s"
                }
                """, exceedCategory);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード400確認
                .andExpect(status().isBadRequest())
                // エラーメッセージ確認
                .andExpect(jsonPath("$.detail").value(containsString("64文字")));
    }

    @Test
    void testCreateExpenseWithNullDescription() throws Exception {
        // Given: 説明=null（オプション）
        String requestBody = """
                {
                  "amount": "100",
                  "category": "交通費",
                  "description": null
                }
                """;

        Expense savedExpense = new Expense();
        savedExpense.setId(5L);
        savedExpense.setAmount(new BigDecimal("100"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated())
                // 説明はnull
                .andExpect(jsonPath("$.description").doesNotExist());
    }

    @Test
    void testCreateExpenseResponseIncludesCreatedAndUpdatedAt() throws Exception {
        // Given: 有効なリクエスト
        String requestBody = """
                {
                  "amount": "100",
                  "category": "交通費"
                }
                """;

        Expense savedExpense = new Expense();
        savedExpense.setId(6L);
        savedExpense.setAmount(new BigDecimal("100"));
        savedExpense.setCategory("交通費");
        savedExpense.setDescription(null);
        savedExpense.setStatus(ExpenseStatus.DRAFT);
        savedExpense.setCreatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));
        savedExpense.setUpdatedAt(LocalDateTime.parse("2026-12-13T10:30:00"));

        when(expenseService.createExpense(any())).thenReturn(savedExpense);

        // When/Then: POSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                // ステータスコード201確認
                .andExpect(status().isCreated())
                // createdAt/updatedAtを確認
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());
    }
}
