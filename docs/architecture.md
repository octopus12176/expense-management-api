# アーキテクチャ・詳細設計書

## 1. 概要

本ドキュメントは、経費管理REST APIの実装に向けて、アーキテクチャ、パッケージ構成、レイヤー別の責任、実装パターンを定義する。

---

## 2. アーキテクチャ概要

### 2.1 採用するアーキテクチャ

**シンプルなレイヤードアーキテクチャ（3層構成）**

```
┌─────────────────────────────────────────────────┐
│          Presentation Layer                     │
│  (REST Endpoint, Request/Response Handling)    │
│          ExpenseController                      │
└────────────────┬────────────────────────────────┘
                 │ (依存)
┌────────────────▼────────────────────────────────┐
│          Business Logic Layer                   │
│  (State Transitions, Business Rules)           │
│          ExpenseService                         │
└────────────────┬────────────────────────────────┘
                 │ (依存)
┌────────────────▼────────────────────────────────┐
│          Data Access Layer                      │
│  (Database Operations via Spring Data JPA)     │
│          ExpenseRepository                      │
└────────────────┬────────────────────────────────┘
                 │ (依存)
┌────────────────▼────────────────────────────────┐
│          Database Layer                         │
│          H2 (In-Memory Database)               │
└─────────────────────────────────────────────────┘
```

### 2.2 設計原則

- **責任分離**: 各レイヤーは明確に異なる責任を持つ
- **依存性の注入**: コンストラクタインジェクション（Lombokの`@RequiredArgsConstructor`）で依存性を管理
- **トランザクション管理**: サービス層で`@Transactional`を使用
- **例外処理**: グローバルな例外ハンドラーで統一的に処理
- **ステートレス設計**: 各操作は独立し、前の操作に依存しない

### 2.3 API仕様の閲覧（Swagger UI）

#### 導入理由

- **仕様の可読性**: `openapi.yaml`をブラウザ上でエンドポイント・スキーマ・エラーレスポンスの一覧として閲覧できる
- **ブラウザからの動作確認**: フロントエンドはスコープ外のため、「Try it out」からcurlなしでAPIを呼び出せる
- **利用者の入口**: アプリケーション起動後、すぐにAPIの仕様確認と試行ができる

Swagger UIは仕様の閲覧・試行のための手段であり、実装が仕様に準拠していることは保証しない。準拠の確認はテストで行う。

#### 方式

API Firstの方針に従い、手書きの`openapi.yaml`（API仕様の正本）をSwagger UIで表示する。コードからの仕様の自動生成は行わない。

- `pom.xml`の`maven-resources-plugin`でビルド時にルートの`openapi.yaml`を`classpath:/static/openapi.yaml`へコピーする。正本の配置はルートのまま変えない
- Swagger UI本体はwebjar（`org.webjars:swagger-ui`）で取り込み、`src/main/resources/static/swagger-ui.html`から`/openapi.yaml`を読み込む
- `webjars-locator-lite`により、HTMLからはバージョン番号なしのパス（`/webjars/swagger-ui/...`）で参照する。バージョンの記載を`pom.xml`に一元化するため
- アクセス先: `http://localhost:8080/swagger-ui.html`

#### 検討した代替案

| 案 | 不採用理由 |
|---|---|
| springdocでコードから仕様を自動生成して表示 | 正本がコードに移りAPI Firstの方針と矛盾する。`openapi.yaml`と同等の説明・例・エラーレスポンスを出すにはコントローラへ大量のアノテーションが必要となり、仕様を二重管理することになる |
| springdocで`openapi.yaml`を表示し、自動生成も残す | `/v3/api-docs`にコード由来の別の仕様が公開され、正本が2つある状態になる |
| springdocで自動生成のみ無効化（`springdoc.api-docs.enabled=false`） | springdoc 3.3.0ではSwagger UIの自動設定も無効化され、404となった（動作確認済み）。回避にはspringdoc内部のBeanを自前で定義する必要があり、バージョンアップ時に壊れるリスクがある |

---

## 3. パッケージ構成

### 3.1 ディレクトリ構造

```
com.example.expense
├── ExpenseManagementApiApplication.java      # Spring Boot メインクラス
├── config/                                    # Spring 設定クラス
│   └── AppConfig.java                         # アプリケーション設定（Bean定義等）
├── controller/                                # REST エンドポイント層
│   ├── ExpenseController.java                 # 経費操作のエンドポイント
│   └── ExceptionAdvice.java                   # グローバル例外ハンドラー
├── domain/                                    # ドメインモデル（Entity）
│   ├── Expense.java                          # 経費エンティティ
│   └── ExpenseStatus.java                    # 経費ステータス列挙型
├── dto/                                       # データ転送オブジェクト
│   ├── CreateExpenseRequest.java             # 作成リクエスト DTO
│   ├── UpdateExpenseRequest.java             # 編集リクエスト DTO
│   └── ExpenseResponse.java                  # レスポンス DTO
├── repository/                                # データアクセス層
│   └── ExpenseRepository.java                # JPA リポジトリ
├── service/                                   # ビジネスロジック層
│   └── ExpenseService.java                   # 経費操作のサービスクラス
├── exception/                                 # カスタム例外
│   ├── ExpenseNotFoundException.java         # 経費不在例外
│   └── InvalidStateTransitionException.java  # 状態遷移エラー例外
└── test/                                      # テストクラス
    ├── service/
    │   └── ExpenseServiceTest.java           # Service層ユニットテスト
    ├── controller/
    │   └── ExpenseControllerTest.java        # Controller層 APIテスト
    ├── repository/
    │   └── ExpenseRepositoryTest.java        # Repository層 Repositoryテスト
    └── integration/
        └── ExpenseIntegrationTest.java       # 統合テスト
```

---

## 4. レイヤー別の責任と実装パターン

### 4.1 Presentation Layer（Controller層）

#### 責任

- HTTPリクエストの受信
- リクエストボディのバリデーションと DTO への変換
- サービス層を呼び出してビジネスロジックを実行
- 結果をレスポンス DTO に変換
- 適切なHTTPステータスコードをレスポンス

#### 実装パターン

```java
@RestController
@RequestMapping("/api/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;

    // POST /api/expenses
    @PostMapping
    public ResponseEntity<ExpenseResponse> createExpense(
            @Valid @RequestBody CreateExpenseRequest request) {
        Expense created = expenseService.createExpense(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ExpenseResponse.from(created));
    }

    // GET /api/expenses/{id}
    @GetMapping("/{id}")
    public ResponseEntity<ExpenseResponse> getExpense(@PathVariable Long id) {
        Expense expense = expenseService.getExpenseById(id);
        return ResponseEntity.ok(ExpenseResponse.from(expense));
    }

    // PUT /api/expenses/{id}
    @PutMapping("/{id}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable Long id,
            @Valid @RequestBody UpdateExpenseRequest request) {
        Expense updated = expenseService.updateExpense(id, request);
        return ResponseEntity.ok(ExpenseResponse.from(updated));
    }

    // DELETE /api/expenses/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteExpense(@PathVariable Long id) {
        expenseService.deleteExpense(id);
        return ResponseEntity.noContent().build();
    }

    // POST /api/expenses/{id}/submit
    @PostMapping("/{id}/submit")
    public ResponseEntity<ExpenseResponse> submitExpense(@PathVariable Long id) {
        Expense submitted = expenseService.submitExpense(id);
        return ResponseEntity.ok(ExpenseResponse.from(submitted));
    }

    // POST /api/expenses/{id}/approve
    @PostMapping("/{id}/approve")
    public ResponseEntity<ExpenseResponse> approveExpense(@PathVariable Long id) {
        Expense approved = expenseService.approveExpense(id);
        return ResponseEntity.ok(ExpenseResponse.from(approved));
    }

    // POST /api/expenses/{id}/reject
    @PostMapping("/{id}/reject")
    public ResponseEntity<ExpenseResponse> rejectExpense(@PathVariable Long id) {
        Expense rejected = expenseService.rejectExpense(id);
        return ResponseEntity.ok(ExpenseResponse.from(rejected));
    }

    // POST /api/expenses/{id}/revert
    @PostMapping("/{id}/revert")
    public ResponseEntity<ExpenseResponse> revertExpenseToDraft(@PathVariable Long id) {
        Expense reverted = expenseService.revertExpenseToDraft(id);
        return ResponseEntity.ok(ExpenseResponse.from(reverted));
    }
}
```

#### キーポイント

- `@RestController`: REST エンドポイントとして機能
- `@Valid`: Bean Validationによるリクエストボディ検証
- `@RequiredArgsConstructor`: Lombokで依存性をコンストラクタインジェクション
- `ResponseEntity`: HTTPステータスコードを明示的に指定
- DTO への変換は `ExpenseResponse.from(entity)` で実装

---

### 4.2 Business Logic Layer（Service層）

#### 責任

- ビジネスロジックの実装（状態遷移、検証）
- トランザクション管理
- リポジトリを通じたデータアクセス
- ビジネスルール違反時の例外スロー

#### 実装パターン

```java
@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository repository;
    private final Clock clock; // テスト対応: 時刻の注入

    // 新規作成
    @Transactional
    public Expense createExpense(CreateExpenseRequest request) {
        // 入力値検証（Controller層で@Validで実施。範囲チェックは丸め前の値に対して行われる）
        Expense expense = new Expense();
        expense.setAmount(roundAmount(request.getAmount()));
        expense.setCategory(request.getCategory());
        expense.setDescription(request.getDescription());
        LocalDateTime now = now();  // createdAtとupdatedAtを同一時刻にする
        expense.setCreatedAt(now);
        expense.setUpdatedAt(now);
        return repository.save(expense);
    }

    // 要件定義3.2: 小数第3位以下は銀行丸め（HALF_EVEN）
    private static BigDecimal roundAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_EVEN);
    }

    // UTCのClockから取得し、秒単位に切り捨てる（12.4参照）
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    // 取得
    @Transactional(readOnly = true)
    public Expense getExpenseById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ExpenseNotFoundException(id));
    }

    // 編集（DRAFT限定）
    @Transactional
    public Expense updateExpense(Long id, UpdateExpenseRequest request) {
        Expense expense = getExpenseById(id);
        
        // ビジネスルール検証: DRAFT状態のみ編集可能
        if (expense.getStatus() != ExpenseStatus.DRAFT) {
            throw new InvalidStateTransitionException(
                    "Cannot update expense with status: " + expense.getStatus());
        }
        
        // 編集可能フィールドの更新
        if (request.getAmount() != null) {
            expense.setAmount(roundAmount(request.getAmount()));
        }
        if (request.getCategory() != null) {
            expense.setCategory(request.getCategory());
        }
        if (request.getDescription() != null) {
            expense.setDescription(request.getDescription());
        }
        
        expense.setUpdatedAt(now());
        return repository.save(expense);
    }

    // 削除（DRAFT/REJECTED限定）
    @Transactional
    public void deleteExpense(Long id) {
        Expense expense = getExpenseById(id);
        
        // ビジネスルール検証
        if (expense.getStatus() != ExpenseStatus.DRAFT && 
            expense.getStatus() != ExpenseStatus.REJECTED) {
            throw new InvalidStateTransitionException(
                    "Cannot delete expense with status: " + expense.getStatus());
        }
        
        repository.deleteById(id);
    }

    // 申請（DRAFT→SUBMITTED）
    @Transactional
    public Expense submitExpense(Long id) {
        Expense expense = getExpenseById(id);
        
        // 状態遷移検証
        if (expense.getStatus() != ExpenseStatus.DRAFT) {
            throw new InvalidStateTransitionException(
                    "Cannot submit expense from " + expense.getStatus() + " status");
        }
        
        expense.setStatus(ExpenseStatus.SUBMITTED);
        expense.setUpdatedAt(now());
        return repository.save(expense);
    }

    // 承認（SUBMITTED→APPROVED）
    @Transactional
    public Expense approveExpense(Long id) {
        Expense expense = getExpenseById(id);
        
        if (expense.getStatus() != ExpenseStatus.SUBMITTED) {
            throw new InvalidStateTransitionException(
                    "Cannot approve expense from " + expense.getStatus() + " status");
        }
        
        expense.setStatus(ExpenseStatus.APPROVED);
        expense.setUpdatedAt(now());
        return repository.save(expense);
    }

    // 却下（SUBMITTED→REJECTED）
    @Transactional
    public Expense rejectExpense(Long id) {
        Expense expense = getExpenseById(id);
        
        if (expense.getStatus() != ExpenseStatus.SUBMITTED) {
            throw new InvalidStateTransitionException(
                    "Cannot reject expense from " + expense.getStatus() + " status");
        }
        
        expense.setStatus(ExpenseStatus.REJECTED);
        expense.setUpdatedAt(now());
        return repository.save(expense);
    }

    // 下書き戻し（REJECTED→DRAFT）
    @Transactional
    public Expense revertExpenseToDraft(Long id) {
        Expense expense = getExpenseById(id);
        
        if (expense.getStatus() != ExpenseStatus.REJECTED) {
            throw new InvalidStateTransitionException(
                    "Cannot revert expense from " + expense.getStatus() + " status");
        }
        
        expense.setStatus(ExpenseStatus.DRAFT);
        expense.setUpdatedAt(now());
        return repository.save(expense);
    }
}
```

#### キーポイント

- `@Service`: サービスクラスとして登録
- `@Transactional`: メソッド開始時にトランザクション開始、メソッド終了時にコミット
- `@Transactional(readOnly = true)`: 読み取り専用トランザクション（最適化）
- Clock注入: 日時操作をテスト可能にする
- 状態遷移検証: `if (expense.getStatus() != ...)` で検証
- 例外スロー: ビジネスルール違反時に `InvalidStateTransitionException` をスロー

---

### 4.3 Data Access Layer（Repository層）

#### 責任

- JPA エンティティのCRUD操作
- カスタムクエリの定義（今回は不要）

#### 実装パターン

```java
@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    // JpaRepositoryが基本的なCRUD操作を提供
    // findById, save, deleteById 等は自動実装
    
    // 必要に応じてカスタムクエリを追加
    // 例：List<Expense> findByStatus(ExpenseStatus status);
}
```

#### キーポイント

- `JpaRepository<Expense, Long>` を継承で、基本的なCRUD操作が自動実装
- 今回のスコープでは、ID による検索・作成・更新・削除のみ必要

---

### 4.4 Domain Model Layer（Entity層）

#### 責任

- ビジネスデータの表現（エンティティ）
- 状態列挙型の定義

#### 実装パターン

```java
@Entity
@Table(name = "expense")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @DecimalMin(value = "0.01")
    @DecimalMax(value = "999999999.99")
    @Column(nullable = false, precision = 11, scale = 2)
    private BigDecimal amount;

    @NotNull
    @Size(min = 1, max = 64)
    @Column(nullable = false, length = 64)
    private String category;

    @Size(max = 500)
    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseStatus status = ExpenseStatus.DRAFT;

    // UTC。サービス層がClockを用いて設定する（12.4参照）
    @NotNull
    @Column(nullable = false, columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;

    @NotNull
    @Column(nullable = false, columnDefinition = "TIMESTAMP")
    private LocalDateTime updatedAt;
}
```

```java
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
```

#### キーポイント

- `@Entity`: JPA エンティティとして宣言
- `@Data`: Lombokで getter/setter/toString 等を自動生成
- `@NotNull`: Bean Validation で null チェック
- `@DecimalMin/@DecimalMax`: 金額の範囲検証
- `@Enumerated(EnumType.STRING)`: ステータスを文字列で保存
- 日時はJPAライフサイクルフック（`@PrePersist/@PreUpdate`）ではなく、サービス層がClockを用いて設定する（12.4参照）

---

### 4.5 Data Transfer Object Layer（DTO層）

#### 責任

- リクエスト/レスポンスデータの表現
- エンティティとの変換

#### 実装パターン

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateExpenseRequest {
    @NotNull
    @DecimalMin(value = "0.01")
    @DecimalMax(value = "999999999.99")
    private BigDecimal amount;

    @NotNull
    @Size(min = 1, max = 64)
    private String category;

    @Size(max = 500)
    private String description;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateExpenseRequest {
    @DecimalMin(value = "0.01")
    @DecimalMax(value = "999999999.99")
    private BigDecimal amount;

    @Size(min = 1, max = 64)
    private String category;

    @Size(max = 500)
    private String description;
}

@Data
@NoArgsConstructor
public class ExpenseResponse {
    private Long id;
    private String amount;  // JSON では文字列
    private String category;
    private String description;
    private String status;
    private String createdAt;  // ISO 8601形式
    private String updatedAt;

    // エンティティからレスポンスへの変換
    public static ExpenseResponse from(Expense expense) {
        ExpenseResponse response = new ExpenseResponse();
        response.setId(expense.getId());
        response.setAmount(expense.getAmount().toPlainString());  // 文字列に変換
        response.setCategory(expense.getCategory());
        response.setDescription(expense.getDescription());
        response.setStatus(expense.getStatus().name());
        response.setCreatedAt(toUtcString(expense.getCreatedAt()));
        response.setUpdatedAt(toUtcString(expense.getUpdatedAt()));
        return response;
    }

    // UTCのLocalDateTimeを「2026-12-12T10:30:00Z」形式で出力する
    private static String toUtcString(LocalDateTime utcDateTime) {
        return utcDateTime.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }
}
```

#### キーポイント

- `@Size`: 文字列長の検証
- `@DecimalMin/@DecimalMax`: 金額範囲の検証
- `from()`: エンティティ → DTO への変換メソッド
- 金額はJSON では文字列（`toPlainString()`で精度損失防止）
- 日時はUTCのISO 8601形式（`Z`付き）で出力する。`LocalDateTime.toString()`は`Z`が付かず、秒が0のとき秒も省略されるため使用しない

---

### 4.6 Exception Layer（例外層）

#### 責任

- ビジネスルール違反時の例外定義
- グローバルな例外ハンドリング

#### 実装パターン

```java
// カスタム例外1: 経費が見つからない
public class ExpenseNotFoundException extends RuntimeException {
    public ExpenseNotFoundException(Long id) {
        super("経費ID " + id + " が見つかりません");
    }
}

// カスタム例外2: 無効な状態遷移
public class InvalidStateTransitionException extends RuntimeException {
    public InvalidStateTransitionException(String message) {
        super(message);
    }
}

// グローバル例外ハンドラー
@RestControllerAdvice
public class ExceptionAdvice extends ResponseEntityExceptionHandler {

    // Spring MVC標準の例外: 親クラスのメソッドを上書きし、titleとdetailを日本語にする
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(status, "不正なリクエスト", "リクエストボディの形式が不正です");
        return handleExceptionInternal(ex, body, headers, status, request);
    }
    // 同様に上書きするメソッド:
    // - handleMethodArgumentNotValid         → 400、detail=「field: message」のカンマ区切り
    // - handleTypeMismatch                   → 400、detail=「パラメータ id の値 abc が不正です」
    // - handleHttpRequestMethodNotSupported  → 405
    // - handleHttpMediaTypeNotSupported      → 415
    // - handleNoResourceFoundException       → 404

    // 全標準例外の共通処理: typeとinstanceを補完する
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            // typeがnullならabout:blank、instanceがnullならリクエストURIを設定
        }
        return response;
    }

    // 独自例外と予期しない例外: @ExceptionHandlerで処理する
    // - ExpenseNotFoundException       → 404「リソースが見つかりません」、detail=例外メッセージ
    // - InvalidStateTransitionException → 409「無効な状態遷移」、detail=例外メッセージ
    // - Exception（予期しないエラー）    → 500「サーバー内部エラー」、detail=「予期しないエラーが発生しました」
    //   （内部情報を漏らさないため、例外メッセージは返さない）
}
```

#### キーポイント

- `RuntimeException` を継承（チェック例外は不使用）
- `@RestControllerAdvice`: グローバル例外ハンドラー
- `ResponseEntityExceptionHandler`を継承する。継承しないと`@ExceptionHandler(Exception.class)`がSpring MVC標準の例外（JSON形式不正、型変換失敗、405、415など）まで捕捉し、クライアントの誤りが500になる
- 親クラスが`MethodArgumentNotValidException`を処理するため、同じ例外を`@ExceptionHandler`で宣言すると起動時に競合する。入力値検証エラーは`handleMethodArgumentNotValid`の上書きで処理する
- `@ExceptionHandler`: 独自例外と予期しない例外に対応するハンドラーメソッド
- 代替案: `spring.mvc.problemdetails.enabled=true`（Spring Boot標準のProblem Details対応）。自前の`@RestControllerAdvice`との優先順位が分かりにくくなるため採用しない
- `ProblemDetail.forStatus()`: RFC 9457準拠のレスポンス生成。Spring Framework 7の`ProblemDetail`はsetterで値を設定する（`withTitle()`等のメソッドは存在しない）
- `type`は`ProblemDetail`の標準フィールド。Spring Framework 7では初期値がnullでJSONに出力されないため、OpenAPIの必須項目を満たすよう`setType(URI.create("about:blank"))`で明示的に設定する。`setProperty("type", ...)`は拡張プロパティとして扱われ標準フィールドと重複するため使用しない

---

## 5. 状態遷移ロジックの実装設計

### 5.1 状態遷移パターン

#### 状態遷移表（再掲）

| 現在の状態 | 次の状態遷移 | メソッド | 条件 |
|-----------|------------|---------|------|
| DRAFT | SUBMITTED | submitExpense() | DRAFT状態のみ |
| SUBMITTED | APPROVED | approveExpense() | SUBMITTED状態のみ |
| SUBMITTED | REJECTED | rejectExpense() | SUBMITTED状態のみ |
| REJECTED | DRAFT | revertExpenseToDraft() | REJECTED状態のみ |

### 5.2 状態遷移ロジックの実装位置

**採用**: サービス層（ExpenseService）で実装

**理由**:
- 状態遷移はビジネスロジックであり、サービス層の責任
- ドメインロジックの集中管理
- テストがしやすい

**パターン**:
```java
@Transactional
public Expense submitExpense(Long id) {
    Expense expense = getExpenseById(id);
    
    // ビジネスルール検証
    if (expense.getStatus() != ExpenseStatus.DRAFT) {
        throw new InvalidStateTransitionException(
            "Cannot submit expense from " + expense.getStatus() + " status");
    }
    
    // ステータス更新
    expense.setStatus(ExpenseStatus.SUBMITTED);
    expense.setUpdatedAt(now());
    
    // 保存
    return repository.save(expense);
}
```

---

## 6. エラーハンドリング設計

### 6.1 エラー分類

| エラー種類 | ステータス | 例外クラス | 原因 |
|----------|-----------|-----------|------|
| **入力値エラー** | 400 | MethodArgumentNotValidException | 値域外、必須項目なしなど（Bean Validation） |
| **リクエスト形式エラー** | 400 | HttpMessageNotReadableException | JSONとして解析できない、型を変換できない値 |
| **パラメータ型エラー** | 400 | MethodArgumentTypeMismatchException | 数値でないIDなど |
| **リソース不在** | 404 | ExpenseNotFoundException | 見つからないID |
| **URL不在** | 404 | NoResourceFoundException | 存在しないURL |
| **メソッド不許可** | 405 | HttpRequestMethodNotSupportedException | サポートしないHTTPメソッド |
| **状態遷移エラー** | 409 | InvalidStateTransitionException | 無効な状態遷移 |
| **メディアタイプ不正** | 415 | HttpMediaTypeNotSupportedException | Content-Typeがapplication/json以外 |
| **サーバーエラー** | 500 | その他の例外 | 予期しないエラー |

Spring MVC標準の例外（400・404（URL不在）・405・415）は`ResponseEntityExceptionHandler`が本来のステータスコードで処理する（4.6参照）。

### 6.2 レスポンス形式（RFC 9457）

```json
{
  "type": "about:blank",
  "status": 409,
  "title": "Invalid State Transition",
  "detail": "Cannot update expense with status APPROVED",
  "instance": "/api/expenses/1"
}
```

---

## 7. 依存性管理

### 7.1 依存性の流れ

```
Controller → Service → Repository → JPA
     ↓          ↓            ↓        ↓
   注入       注入          注入     自動
 (Constructor (Required    (Interface
  Injection)Constructor)  Inheritance)
```

### 7.2 設定方法

```java
// AppConfig.java - Bean定義
@Configuration
public class AppConfig {
    @Bean
    public Clock clock() {
        return Clock.systemUTC();  // 日時はUTCで管理する（要件定義3.4）
    }
}

// application.properties または application.yml での設定
spring.datasource.url=jdbc:h2:mem:testdb
spring.datasource.driverClassName=org.h2.Driver
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=create-drop
spring.h2.console.enabled=true
```

---

## 8. トランザクション管理

### 8.1 トランザクション分離レベル

- **設定**: Spring Boot デフォルトの READ_COMMITTED を使用
- **理由**: 小規模APIでは READ_COMMITTED で十分（ダーティリードは防止、ファントムリードは許容）
- **設定方法**: application.yml で `spring.jpa.properties.hibernate.connection.isolation=2`

### 8.2 トランザクション設定

```java
// Service層でトランザクション開始・終了
// 1つの操作 = 1つのトランザクション（複数操作は複数トランザクション）
@Transactional
public Expense updateExpense(Long id, UpdateExpenseRequest request) {
    Expense expense = getExpenseById(id);  // 読み取り
    // ... 編集処理
    return repository.save(expense);  // 書き込み・コミット
}
```

### 8.3 読み取り専用トランザクション

```java
@Transactional(readOnly = true)
public Expense getExpenseById(Long id) {
    return repository.findById(id)
            .orElseThrow(() -> new ExpenseNotFoundException(id));
}
```

---

## 9. テスト構造

### 9.1 テストレベル別の対象範囲

| テストレベル | 対象 | テストクラス | ツール |
|------------|------|-------------|-------|
| **ユニット** | Service層のビジネスロジック | ExpenseServiceTest | JUnit + Mockito |
| **API** | Controller層のエンドポイント | ExpenseControllerTest | MockMvc |
| **Repository** | データベース操作 | ExpenseRepositoryTest | @DataJpaTest |
| **統合** | 複数層の連携 | ExpenseIntegrationTest | @SpringBootTest |

### 9.2 テストの特徴

- **状態遷移テスト**: 各状態からの遷移が正しく機能することを検証
- **エラーケーステスト**: 無効な状態遷移がエラーになることを検証
- **MockMvc**: REST エンドポイントのテスト
- **@DataJpaTest**: JPA操作のテスト

---

## 10. 実装順序

### 推奨される実装順序（TDD順）

1. **Entity + Enum定義** (`Expense.java`, `ExpenseStatus.java`)
2. **Repository定義** (`ExpenseRepository.java`)
3. **DTO定義** (Request/Response DTOs)
4. **Service層実装** (`ExpenseService.java`) + テスト
5. **Exception定義** (カスタム例外)
6. **Controller実装** (`ExpenseController.java`) + テスト
7. **グローバル例外ハンドラー実装** (`ExceptionAdvice.java`)
8. **統合テスト** (`ExpenseIntegrationTest.java`)

### 各ステップでのTDD

```
1. テストを書く（Red）
2. 最小限の実装（Green）
3. リファクタリング（Refactor）
```

---

## 11. モダンJavaの活用

### 11.1 Java 25機能の適用

| 機能 | 用途 | 例 |
|------|------|---|
| **Record** | DTOの簡潔な定義 | `record CreateExpenseRequest(...)` |
| **Sealed Classes** | ステータスの型安全性向上 | `sealed class ExpenseStatus` |
| **Pattern Matching** | 例外処理の簡潔化 | `if (e instanceof ExpenseNotFoundException)` |
| **Text Blocks** | 複数行文字列（SQL等） | 多行クエリ定義 |

### 11.2 採用判断

- **Record**: DTO層で検討（データ不変性、コード削減）
- **Sealed Classes**: Entity層で検討（継承階層の制限）
- **Pattern Matching**: 例外ハンドラーで活用可能

---

## 12. 設計判断の根拠

### 12.1 レイヤードアーキテクチャの採用理由

- **シンプル**: 学習用ポートフォリオに最適
- **標準的**: 一般的なSpring Boot実装パターン
- **テスト可能**: 各レイヤーを独立してテスト
- **代替案**: DDD、Clean Architecture → 過剰設計のため採用しない

### 12.2 Springを活用する理由

- **生産性**: 依存性注入、トランザクション管理など自動化
- **標準化**: Spring Bootはデファクトスタンダード
- **テスト**: @SpringBootTest、MockMvcなど豊富なテストサポート

### 12.3 状態遷移をService層で実装する理由

- **ビジネスロジック**: 状態遷移はビジネスルール
- **テスト容易性**: Service層のテストが充実
- **保守性**: ロジック集約で変更が容易

### 12.4 日時の扱い

- **採用**: 内部は`LocalDateTime`をUTCとして保持し、レスポンスでは`Z`付きのISO 8601（例: `2026-12-12T10:30:00Z`）で出力する（要件定義3.4）
- **Clock**: `Clock.systemUTC()`をBean定義し、サービス層に注入する。テストでは`Clock.fixed(...)`を渡して時刻を固定する
- **精度**: 秒単位に切り捨てる。OpenAPIの例に合わせ、レスポンスにマイクロ秒が出ないようにするため
- **設定位置**: サービス層で設定する。createdAtとupdatedAtは同一の時刻を使う
- **JPAライフサイクルフック（`@PrePersist/@PreUpdate`）を採用しない理由**: エンティティにClockを注入できず、テストで時刻を固定できない。また`@PreUpdate`がサービス層で設定したupdatedAtを上書きしてしまう
- **代替案**: `Instant`/`OffsetDateTime`で保持する案。型でUTCを表現できる利点があるが、要件定義の「`LocalDateTime`（UTC）で管理」を優先した

### 12.5 金額の丸め

- **採用**: サービス層で`setScale(2, RoundingMode.HALF_EVEN)`により小数第2位へ銀行丸めする（要件定義3.2）
- **範囲チェック**: 丸め前の入力値に対して、Bean Validation（`@DecimalMin/@DecimalMax`）で行う。例: `0.006`は丸めると`0.01`になるが400 Bad Request
- **理由**: 入力値検証（Controller層の`@Valid`）と業務ルール（サービス層の丸め）の責務分担を保つため
- **代替案**: 丸め後の値で範囲チェックする案。範囲チェックをサービス層に移す必要があり、入力値検証と業務ルールの境界が曖昧になるため採用しない

---

**作成日**: 2026-12-12  
**更新日**: 2026-12-13（日時・金額丸めの設計判断を追記、コード例を実装に合わせて修正。例外ハンドラーをResponseEntityExceptionHandler継承に変更）  
**バージョン**: 1.1
