package com.example.expense.controller;

import com.example.expense.domain.Expense;
import com.example.expense.domain.ExpenseStatus;
import com.example.expense.dto.CreateExpenseRequest;
import com.example.expense.service.ExpenseService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ExpenseController.class)
class ExpenseControllerTest {

    private static final LocalDateTime FIXED_TIME = LocalDateTime.parse("2026-12-13T10:30:00");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExpenseService expenseService;

    private static Expense draftExpense(String amount, String category, String description) {
        return new Expense(1L, new BigDecimal(amount), category, description,
                ExpenseStatus.DRAFT, FIXED_TIME, FIXED_TIME);
    }

    @Test
    void testCreateExpenseReturns201Created() throws Exception {
        String requestBody = """
                {
                  "amount": "1500.50",
                  "category": "交通費",
                  "description": "Train to Tokyo"
                }
                """;
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("1500.50", "交通費", "Train to Tokyo"));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.amount").value("1500.50"))
                .andExpect(jsonPath("$.category").value("交通費"))
                .andExpect(jsonPath("$.description").value("Train to Tokyo"))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        ArgumentCaptor<CreateExpenseRequest> captor = ArgumentCaptor.forClass(CreateExpenseRequest.class);
        verify(expenseService).createExpense(captor.capture());
        assertThat(captor.getValue().getAmount()).isEqualTo(new BigDecimal("1500.50"));
        assertThat(captor.getValue().getCategory()).isEqualTo("交通費");
        assertThat(captor.getValue().getDescription()).isEqualTo("Train to Tokyo");
    }

    @Test
    void testCreateExpenseWithMissingAmount() throws Exception {
        String requestBody = """
                {
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("不正なリクエスト"))
                .andExpect(jsonPath("$.instance").value("/api/expenses"))
                .andExpect(jsonPath("$.detail").value(containsString("金額は必須です")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithZeroAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "0",
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("金額は0より大きくしてください")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithNegativeAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "-100",
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("金額は0より大きくしてください")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseValidatesAmountBeforeRounding() throws Exception {
        // 丸めると0.01になる値でも、丸める前の値で範囲チェックする
        String requestBody = """
                {
                  "amount": "0.006",
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("金額は0より大きくしてください")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithExceedingAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "1000000000",
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("999,999,999.99")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithEmptyCategory() throws Exception {
        String requestBody = """
                {
                  "amount": "100",
                  "category": ""
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("カテゴリ")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithMissingCategory() throws Exception {
        String requestBody = """
                {
                  "amount": "100"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("カテゴリは必須です")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithValidMinimumAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "0.01",
                  "category": "交通費"
                }
                """;
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("0.01", "交通費", null));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("0.01"));
    }

    @Test
    void testCreateExpenseWithValidMaximumAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "999999999.99",
                  "category": "交通費"
                }
                """;
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("999999999.99", "交通費", null));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("999999999.99"));
    }

    @Test
    void testCreateExpenseWithValidMaximumCategoryLength() throws Exception {
        String maxCategory = "a".repeat(64);
        String requestBody = """
                {
                  "amount": "100",
                  "category": "%s"
                }
                """.formatted(maxCategory);
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("100", maxCategory, null));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value(maxCategory));
    }

    @Test
    void testCreateExpenseWithExceedingCategoryLength() throws Exception {
        String requestBody = """
                {
                  "amount": "100",
                  "category": "%s"
                }
                """.formatted("a".repeat(65));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("64文字")));

        verifyNoInteractions(expenseService);
    }

    @Test
    void testCreateExpenseWithNullDescription() throws Exception {
        String requestBody = """
                {
                  "amount": "100",
                  "category": "交通費",
                  "description": null
                }
                """;
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("100", "交通費", null));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void testCreateExpenseResponseIncludesCreatedAndUpdatedAt() throws Exception {
        String requestBody = """
                {
                  "amount": "100",
                  "category": "交通費"
                }
                """;
        when(expenseService.createExpense(any()))
                .thenReturn(draftExpense("100", "交通費", null));

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").value("2026-12-13T10:30:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-12-13T10:30:00Z"));
    }
}
