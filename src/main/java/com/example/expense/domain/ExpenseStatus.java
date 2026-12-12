package com.example.expense.domain;

public enum ExpenseStatus {
    DRAFT("下書き"),
    SUBMITTED("申請中"),
    APPROVED("承認"),
    REJECTED("却下");

    private final String displayName;

    ExpenseStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
