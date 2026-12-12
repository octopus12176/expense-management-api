package com.example.expense.domain;

/**
 * 経費の状態を表すenum。
 * <p>
 * 状態遷移ルール：
 * <ul>
 *   <li>DRAFT → SUBMITTED（申請）</li>
 *   <li>SUBMITTED → APPROVED（承認）または REJECTED（却下）</li>
 *   <li>REJECTED → DRAFT（下書きに戻す）</li>
 *   <li>APPROVED は最終状態であり、遷移不可</li>
 * </ul>
 * </p>
 */
public enum ExpenseStatus {
    /** 下書き状態。編集・削除・申請が可能 */
    DRAFT("下書き"),

    /** 申請中状態。承認・却下が可能 */
    SUBMITTED("申請中"),

    /** 承認状態。変更・削除・差し戻し不可。最終状態 */
    APPROVED("承認"),

    /** 却下状態。下書きに戻すことが可能 */
    REJECTED("却下");

    private final String displayName;

    ExpenseStatus(String displayName) {
        this.displayName = displayName;
    }

    /**
     * 状態の表示名を返す。
     *
     * @return 日本語の表示名。nullは返さない
     */
    public String getDisplayName() {
        return displayName;
    }
}
