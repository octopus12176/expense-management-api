package com.example.expense.controller;

import com.example.expense.exception.ExpenseNotFoundException;
import com.example.expense.exception.InvalidStateTransitionException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;

/**
 * REST API全体の例外をRFC 9457 Problem Details形式のレスポンスに変換する。
 * <p>
 * Spring MVC標準の例外（型変換失敗、JSON形式不正、405、415、存在しないURLなど）は
 * {@link ResponseEntityExceptionHandler}により本来のステータスコードで処理し、
 * titleとdetailのみ日本語に置き換える。
 * すべてのレスポンスで{@code type}は{@code about:blank}、{@code instance}はリクエストURIとなる。
 * </p>
 */
@RestControllerAdvice
public class ExceptionAdvice extends ResponseEntityExceptionHandler {

    // Spring Framework 7ではProblemDetail.typeの初期値がnullでJSONに出力されないため、明示的に設定する
    private static final URI BLANK_TYPE = URI.create("about:blank");

    private static final String TITLE_BAD_REQUEST = "不正なリクエスト";
    private static final String TITLE_NOT_FOUND = "リソースが見つかりません";

    /**
     * Bean Validationの入力値検証エラーを400で返す。
     * detailには検証に失敗したすべてのフィールドと理由を「field: message」形式のカンマ区切りで含める。
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .reduce((a, b) -> a + ", " + b)
                .orElse("入力値の検証に失敗しました");
        return handleExceptionInternal(ex, problem(status, TITLE_BAD_REQUEST, detail), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String name = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        String detail = "パラメータ " + name + " の値 " + ex.getValue() + " が不正です";
        return handleExceptionInternal(ex, problem(status, TITLE_BAD_REQUEST, detail), headers, status, request);
    }

    /**
     * JSONとして解析できない、または型を変換できないリクエストボディを400で返す。
     * 解析エラーの詳細（内部のクラス名や位置）はレスポンスに含めない。
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(status, TITLE_BAD_REQUEST, "リクエストボディの形式が不正です");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        ProblemDetail body = problem(status, "許可されていないメソッド",
                ex.getMethod() + " メソッドはサポートされていません");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(status, "サポートされていないメディアタイプ",
                "Content-Type は application/json を指定してください");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(status, TITLE_NOT_FOUND, "指定されたURLは存在しません");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /**
     * 個別に上書きしていない標準例外も含め、すべての標準例外のレスポンスでtypeとinstanceを補完する。
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            if (problem.getType() == null) {
                problem.setType(BLANK_TYPE);
            }
            if (problem.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
                problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
            }
        }
        return response;
    }

    @ExceptionHandler(ExpenseNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleExpenseNotFound(
            ExpenseNotFoundException e, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, TITLE_NOT_FOUND, e.getMessage(), request);
    }

    /**
     * 業務ルール違反（現在の状態では許可されない操作）を409で返す。
     */
    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<ProblemDetail> handleInvalidStateTransition(
            InvalidStateTransitionException e, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, "無効な状態遷移", e.getMessage(), request);
    }

    /**
     * 上記以外の予期しない例外を500で返す。
     * 内部情報を漏らさないため、例外メッセージはレスポンスに含めない。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(Exception e, HttpServletRequest request) {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "サーバー内部エラー", "予期しないエラーが発生しました", request);
    }

    private static ProblemDetail problem(HttpStatusCode status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }

    private static ResponseEntity<ProblemDetail> response(
            HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = problem(status, title, detail);
        problem.setType(BLANK_TYPE);
        problem.setInstance(URI.create(request.getRequestURI()));
        return ResponseEntity.status(status).body(problem);
    }
}
