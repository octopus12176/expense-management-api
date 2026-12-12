package com.example.expense.exception;

public class ExpenseNotFoundException extends RuntimeException {

    public ExpenseNotFoundException(Long id) {
        super("経費ID " + id + " が見つかりません");
    }
}
