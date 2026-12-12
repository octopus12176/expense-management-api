package com.example.expense.controller;

import com.example.expense.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class ExpenseControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ExpenseRepository expenseRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        expenseRepository.deleteAll();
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

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.amount").value("1500.50"))
                .andExpect(jsonPath("$.category").value("交通費"))
                .andExpect(jsonPath("$.description").value("Train to Tokyo"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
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
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("不正なリクエスト"))
                .andExpect(jsonPath("$.detail").value(containsString("金額は必須です")));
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
    }

    @Test
    void testCreateExpenseWithValidMinimumAmount() throws Exception {
        String requestBody = """
                {
                  "amount": "0.01",
                  "category": "交通費"
                }
                """;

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

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("999999999.99"));
    }

    @Test
    void testCreateExpenseWithValidMaximumCategoryLength() throws Exception {
        String maxCategory = "a".repeat(64);
        String requestBody = String.format("""
                {
                  "amount": "100",
                  "category": "%s"
                }
                """, maxCategory);

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated());
    }

    @Test
    void testCreateExpenseWithExceedingCategoryLength() throws Exception {
        String exceedCategory = "a".repeat(65);
        String requestBody = String.format("""
                {
                  "amount": "100",
                  "category": "%s"
                }
                """, exceedCategory);

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("64文字")));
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

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated());
    }

    @Test
    void testCreateExpenseResponseIncludesCreatedAndUpdatedAt() throws Exception {
        String requestBody = """
                {
                  "amount": "100",
                  "category": "交通費"
                }
                """;

        mockMvc.perform(post("/api/expenses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());
    }
}
