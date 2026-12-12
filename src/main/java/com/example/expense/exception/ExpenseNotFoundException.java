package com.example.expense.exception;

/**
 * 指定された経費IDが見つからない場合に発生する例外。
 * <p>
 * HTTP 404 Not Foundに対応する
 * </p>
 */
public class ExpenseNotFoundException extends RuntimeException {

    /**
     * 経費IDが見つからないことを表す例外を構築
     *
     * @param id 見つからなかった経費ID
     */
    public ExpenseNotFoundException(Long id) {
        super("経費ID " + id + " が見つかりません");
    }
}
