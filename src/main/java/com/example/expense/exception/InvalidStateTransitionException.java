package com.example.expense.exception;

/**
 * 無効な状態遷移が試みられた場合に発生する例外。
 * <p>
 * 例えば、APPROVEDから別の状態への遷移、またはDRAFTからAPPROVEDへの直接遷移など。
 * HTTP 409 Conflictに対応する
 * </p>
 */
public class InvalidStateTransitionException extends RuntimeException {

    /**
     * 無効な状態遷移を表す例外を構築
     *
     * @param message 状態遷移が無効であることを説明するメッセージ。nullは不可
     */
    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
