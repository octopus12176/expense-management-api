package com.example.expense.integration;

import com.example.expense.domain.Expense;
import com.example.expense.domain.ExpenseStatus;
import com.example.expense.repository.ExpenseRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class ExpenseIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ExpenseRepository expenseRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        expenseRepository.deleteAll();
    }

    @Test
    void testCreateExpenseAndVerifyInDatabase() throws Exception {
        // Given: 有効なリクエスト
        String requestBody = """
                {
                  "amount": "1500.50",
                  "category": "交通費",
                  "description": "Train to Tokyo"
                }
                """;

        // When: POSTリクエスト実行
        var mvcResult = mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        // レスポンスから ID を抽出
        String responseContent = mvcResult.getResponse().getContentAsString();
        var responseBody = objectMapper.readTree(responseContent);
        Long createdId = responseBody.get("id").asLong();

        // Then: DB から経費を取得して確認
        Expense savedExpense = expenseRepository.findById(createdId)
                .orElseThrow(() -> new AssertionError("Expense not found in database"));

        assertThat(savedExpense)
                .hasFieldOrPropertyWithValue("id", createdId)
                .hasFieldOrPropertyWithValue("amount", new BigDecimal("1500.50"))
                .hasFieldOrPropertyWithValue("category", "交通費")
                .hasFieldOrPropertyWithValue("description", "Train to Tokyo")
                .hasFieldOrPropertyWithValue("status", ExpenseStatus.DRAFT);

        assertThat(savedExpense.getCreatedAt()).isNotNull();
        assertThat(savedExpense.getUpdatedAt()).isNotNull();
    }

    @Test
    void testCreateAndRetrieveExpense() throws Exception {
        // Given: 有効なリクエスト
        String requestBody = """
                {
                  "amount": "2000",
                  "category": "食事",
                  "description": "Lunch"
                }
                """;

        // When: POSTリクエスト実行
        var mvcResult = mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        // レスポンスから ID を抽出
        String responseContent = mvcResult.getResponse().getContentAsString();
        var responseBody = objectMapper.readTree(responseContent);
        Long createdId = responseBody.get("id").asLong();

        // Then: GETリクエストで取得確認
        mockMvc.perform(get("/api/expenses/{id}", createdId)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdId))
                .andExpect(jsonPath("$.amount").value("2000"))
                .andExpect(jsonPath("$.category").value("食事"))
                .andExpect(jsonPath("$.description").value("Lunch"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void testCreateMultipleExpenses() throws Exception {
        // Given: 2つの異なる経費リクエスト
        String request1 = """
                {
                  "amount": "1000",
                  "category": "交通費"
                }
                """;

        String request2 = """
                {
                  "amount": "5000",
                  "category": "宿泊"
                }
                """;

        // When: 2つのPOSTリクエスト実行
        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request1))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request2))
                .andExpect(status().isCreated());

        // Then: DB に 2つの経費が保存
        assertThat(expenseRepository.findAll()).hasSize(2);
    }

    @Test
    void testCreateExpenseWithMinimumBoundaryAmount() throws Exception {
        // Given: 最小有効金額
        String requestBody = """
                {
                  "amount": "0.01",
                  "category": "交通費"
                }
                """;

        // When: POSTリクエスト実行
        var mvcResult = mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        // レスポンスから ID を抽出
        String responseContent = mvcResult.getResponse().getContentAsString();
        var responseBody = objectMapper.readTree(responseContent);
        Long createdId = responseBody.get("id").asLong();

        // Then: DB で確認
        Expense savedExpense = expenseRepository.findById(createdId)
                .orElseThrow();
        assertThat(savedExpense.getAmount()).isEqualByComparingTo(new BigDecimal("0.01"));
    }

    @Test
    void testCreateExpenseWithMaximumBoundaryAmount() throws Exception {
        // Given: 最大有効金額
        String requestBody = """
                {
                  "amount": "999999999.99",
                  "category": "交通費"
                }
                """;

        // When: POSTリクエスト実行
        var mvcResult = mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        // レスポンスから ID を抽出
        String responseContent = mvcResult.getResponse().getContentAsString();
        var responseBody = objectMapper.readTree(responseContent);
        Long createdId = responseBody.get("id").asLong();

        // Then: DB で確認
        Expense savedExpense = expenseRepository.findById(createdId)
                .orElseThrow();
        assertThat(savedExpense.getAmount()).isEqualByComparingTo(new BigDecimal("999999999.99"));
    }
}
