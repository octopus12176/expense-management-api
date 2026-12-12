package com.example.expense.controller;

import com.example.expense.exception.ExpenseNotFoundException;
import com.example.expense.exception.InvalidStateTransitionException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * REST API全体の例外ハンドリングを行うアドバイスクラス。
 * <p>
 * RFC 9457 Problem Detailsフォーマットに基づいてエラーレスポンスを統一する。
 * 各例外型に対応するハンドラメソッドを定義し、適切なHTTPステータスコードを返す
 * </p>
 */
@RestControllerAdvice
public class ExceptionAdvice {

    // Spring Framework 7ではProblemDetail.typeの初期値がnullでJSONに出力されないため、明示的に設定する
    private static final java.net.URI BLANK_TYPE = java.net.URI.create("about:blank");

    /**
     * Bean Validationの入力値検証エラーを処理。
     * <p>
     * HTTP 400 Bad Requestで返却。エラーメッセージには検証失敗したフィールドと理由を集約
     * </p>
     *
     * @param 例外 MethodArgumentNotValidException
     * @param リクエスト HttpServletRequest
     * @return HTTP 400 + Problem Detail形式のレスポンス
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationError(
            MethodArgumentNotValidException e, HttpServletRequest request) {
        // 複数の検証エラーがある場合、フィールド名とメッセージをカンマ区切りで結合
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .reduce((a, b) -> a + ", " + b)
                .orElse("入力値の検証に失敗しました");

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("不正なリクエスト");
        problem.setDetail(detail);
        problem.setType(BLANK_TYPE);
        problem.setInstance(java.net.URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    /**
     * 経費が見つからない場合の例外を処理。
     * <p>
     * HTTP 404 Not Foundで返却
     * </p>
     *
     * @param 例外 ExpenseNotFoundException
     * @param リクエスト HttpServletRequest
     * @return HTTP 404 + Problem Detail形式のレスポンス
     */
    @ExceptionHandler(ExpenseNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleExpenseNotFound(
            ExpenseNotFoundException e, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setTitle("リソースが見つかりません");
        problem.setDetail(e.getMessage());
        problem.setType(BLANK_TYPE);
        problem.setInstance(java.net.URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    /**
     * 無効な状態遷移を試みた場合の例外を処理。
     * <p>
     * HTTP 409 Conflictで返却。ビジネスルール違反を示す
     * </p>
     *
     * @param 例外 InvalidStateTransitionException
     * @param リクエスト HttpServletRequest
     * @return HTTP 409 + Problem Detail形式のレスポンス
     */
    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<ProblemDetail> handleInvalidStateTransition(
            InvalidStateTransitionException e, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setTitle("無効な状態遷移");
        problem.setDetail(e.getMessage());
        problem.setType(BLANK_TYPE);
        problem.setInstance(java.net.URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    /**
     * 予期しない例外をキャッチした場合のフォールバックハンドラ。
     * <p>
     * HTTP 500 Internal Server Errorで返却。詳細メッセージは隠蔽し、
     * 一般的なメッセージを返す
     * </p>
     *
     * @param 例外 Exception
     * @param リクエスト HttpServletRequest
     * @return HTTP 500 + Problem Detail形式のレスポンス
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneralException(
            Exception e, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        problem.setTitle("サーバー内部エラー");
        problem.setDetail("予期しないエラーが発生しました");
        problem.setType(BLANK_TYPE);
        problem.setInstance(java.net.URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }
}
