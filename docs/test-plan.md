# テスト設計書

## 1. 概要

本ドキュメントは、経費管理REST APIのテスト戦略、テストケース設計、実装上のベストプラクティスを定義する。

TDD（テスト駆動開発）に基づき、要件・仕様を起点としてテストケースを設計する。

---

## 2. テスト戦略

### 2.1 基本方針

- **要件起点**: 要件定義書（docs/requirements.md）をベースにテストケースを設計
- **テスト独立性**: 各テストは独立して実行可能で、実行順序に依存しない
- **振る舞いの検証**: 実装詳細よりも「入力に対する出力」を検証
- **カバレッジ**: 重要なビジネスロジックの完全カバーを重視。数値目標化しない
- **業務リスク起点**: テストケース数は業務リスクに基づいて決定

### 2.2 テストの実施順序（TDD）

```
1. Red   : テストコードを書く（失敗する）
2. Green : 最小限の実装コードを書く（成功する）
3. Refactor : コードを改善する
```

---

## 3. テストレベルと範囲

### 3.1 テストレベルの定義

| レベル | 対象 | テストクラス | 実装ツール | 目的 |
|--------|------|-------------|----------|------|
| **ユニット** | Service層のメソッド | ExpenseServiceTest | JUnit + Mockito | ビジネスロジックの正確性 |
| **API** | Controller層のエンドポイント | ExpenseControllerTest | MockMvc | REST API仕様への準拠 |
| **統合** | 複数層の連携 | ExpenseIntegrationTest | @SpringBootTest | 全体的な動作確認 |

**Repositoryテスト（`@DataJpaTest`）は現時点では作成しない。**

- `ExpenseRepository`は`JpaRepository`を継承するのみで独自クエリを持たない。この状態でテストしても検証対象はSpring Data JPA自体の動作となり、業務ルールの検証にならない
- データベースの制約（必須項目、金額の桁数、ステータスの文字列保存）は、実際のH2を使う統合テストで確認する
- 独自クエリを追加する場合は、その時点でRepositoryテストを作成する

### 3.2 テストケース数の目安

| レベル | 対象 | テストケース数 | 理由 |
|--------|------|-------------|------|
| **ユニット** | Service (8操作 × 3～5パターン) | 30～40 | 正常系・異常系・エッジケース |
| **API** | Controller (8エンドポイント × 3パターン) | 20～25 | ステータスコード、エラーレスポンス |
| **統合** | エンドツーエンドユースケース | 5～10 | 実際の業務フロー |

**合計**: 55～75 テストケース（数値自体が目標でなく、必要な範囲をカバー）

---

## 4. テスト技法

### 4.1 同値分割（Equivalence Partitioning）

入力値を「有効」「無効」に分けて、各グループから代表値を選択。

#### 例1: 金額入力

| パーティション | 代表値 | ステータス | テストケース |
|-------------|--------|----------|-----------|
| 0以下 | -100, 0 | 無効 | 金額が負またはゼロで拒否 |
| 有効範囲 | 100.50 | 有効 | 金額が受け入れられる |
| 上限値超過 | 1000000000 | 無効 | 金額が上限超過で拒否 |

#### 例2: カテゴリ入力

| パーティション | 代表値 | ステータス | テストケース |
|-------------|--------|----------|-----------|
| 空文字列 | "" | 無効 | カテゴリが空で拒否 |
| 有効範囲 | "交通費" | 有効 | カテゴリが受け入れられる |
| 超長 | 65文字以上 | 無効 | カテゴリが64文字超過で拒否 |

### 4.2 境界値分析（Boundary Value Analysis）

有効範囲の境界値を重点的にテスト。

#### 例1: 金額の境界値

| ケース | 値 | 説明 |
|--------|-----|------|
| 最小有効値 - 1 | 0.00 | 無効（0以下） |
| 最小有効値 | 0.01 | 有効（最小） |
| 最小有効値 + 1 | 0.02 | 有効 |
| 最大有効値 - 1 | 999999999.98 | 有効 |
| 最大有効値 | 999999999.99 | 有効（最大） |
| 最大有効値 + 1 | 1000000000.00 | 無効（超過） |

#### 例2: カテゴリの文字数境界値

| ケース | 値 | 説明 |
|--------|-----|------|
| 最小 - 1 | "" | 無効（空） |
| 最小 | "a" | 有効（1文字） |
| 最大 | "a" × 64 | 有効（64文字） |
| 最大 + 1 | "a" × 65 | 無効（65文字） |

### 4.3 状態遷移テスト（State Transition Testing）

各状態からの遷移が正しく機能し、無効な遷移がエラーになることを検証。

#### 状態遷移テストマトリクス

| 現在の状態 | 次の操作 | 遷移先 | 結果 | テストケース |
|----------|--------|--------|------|-----------|
| DRAFT | submit | SUBMITTED | ✓ | DRAFT→SUBMITTEDが成功 |
| DRAFT | approve | - | ✗ | DRAFTで承認は拒否（409） |
| DRAFT | reject | - | ✗ | DRAFTで却下は拒否（409） |
| DRAFT | revert | - | ✗ | DRAFTで下書き戻しは拒否（409） |
| SUBMITTED | submit | - | ✗ | SUBMITTEDで再申請は拒否（409） |
| SUBMITTED | approve | APPROVED | ✓ | SUBMITTED→APPROVEDが成功 |
| SUBMITTED | reject | REJECTED | ✓ | SUBMITTED→REJECTEDが成功 |
| SUBMITTED | revert | - | ✗ | SUBMITTEDで下書き戻しは拒否（409） |
| APPROVED | update | - | ✗ | APPROVED経費の編集は拒否（409） |
| APPROVED | delete | - | ✗ | APPROVED経費の削除は拒否（409） |
| APPROVED | revert | - | ✗ | APPROVED経費の下書き戻しは拒否（409） |
| REJECTED | revert | DRAFT | ✓ | REJECTED→DRAFTが成功 |
| REJECTED | submit | SUBMITTED | ✓ | DRAFT→SUBMITTEDが成功（再申請） |

---

## 5. 操作別テストケース設計

### 5.1 新規作成（Create）

#### テストケース一覧

| ID | 入力 | 期待結果 | テスト技法 |
|---|-----|--------|----------|
| TC-C-001 | 金額=100.50, カテゴリ="交通費" | ステータスコード201、ステータス=DRAFT | 正常系 |
| TC-C-002 | 金額=0 | ステータスコード400、エラーメッセージあり | 同値分割（無効） |
| TC-C-003 | 金額=-100 | ステータスコード400 | 同値分割（無効） |
| TC-C-004 | 金額=0.01 | ステータスコード201 | 境界値（最小有効値） |
| TC-C-005 | 金額=999999999.99 | ステータスコード201 | 境界値（最大有効値） |
| TC-C-006 | 金額=1000000000 | ステータスコード400 | 境界値（超過） |
| TC-C-007 | カテゴリ="" | ステータスコード400 | 同値分割（空） |
| TC-C-008 | カテゴリ="a"×64 | ステータスコード201 | 境界値（最大64文字） |
| TC-C-009 | カテゴリ="a"×65 | ステータスコード400 | 境界値（超過） |
| TC-C-010 | 説明=null | ステータスコード201 | オプションフィールド |
| TC-C-011 | 金額=100.125 / 100.135 | 100.12 / 100.14 に丸めて保存・返却 | 業務ルール（HALF_EVEN） |
| TC-C-012 | 金額=0.006 | ステータスコード400（丸め前の値で範囲チェック） | 境界値（丸め前判定） |
| TC-C-013 | 有効な入力 | createdAt/updatedAtが`Z`付き・秒までのISO 8601（例: `2026-12-13T10:30:00Z`） | 出力形式 |
| TC-C-014 | 有効な入力 | createdAt=updatedAt=Clockの時刻（UTC） | Clock固定 |
| TC-C-015 | 金額なし | ステータスコード400（「金額は必須です」） | 必須チェック |
| TC-C-016 | カテゴリなし | ステータスコード400（「カテゴリは必須です」） | 必須チェック |

#### テストレベルの割り当て

入力値検証はController層の`@Valid`、丸め・日時設定・DRAFT固定はサービス層の責務であるため、各テストケースを責務を持つ層で検証する。

| ID | Service（Mockito） | Controller（@WebMvcTest） | 統合（@SpringBootTest） |
|---|:---:|:---:|:---:|
| TC-C-001 | ○ 入力値の設定・DRAFT | ○ 201・レスポンス変換 | ○ DB保存 |
| TC-C-002, 003, 006, 007, 009, 015, 016 | - | ○ 400・Serviceが呼ばれない | - |
| TC-C-004, 005 | - | ○ 201 | ○ DBの桁数（precision 11, scale 2）で保存可能 |
| TC-C-008 | - | ○ | - |
| TC-C-010 | ○ nullのまま保存 | ○ | - |
| TC-C-011 | ○ パラメータ化テスト | - | ○ レスポンスが丸め後の値 |
| TC-C-012 | - | ○ | - |
| TC-C-013 | ○ 秒単位に切り捨て | ○ `Z`付きの出力形式 | - |
| TC-C-014 | ○ | - | - |

**TC-C-004, 005をServiceで検証しない理由**: 範囲チェックはController層で行われ、サービス層は値を受け取るだけのため、Serviceテストで境界値を与えても検証できる振る舞いがない。

#### テスト実装の方針

- **Serviceテスト**: `ExpenseRepository`をモック化し、`Clock.fixed(...)`をコンストラクタで注入する。`save`に渡された`Expense`を`ArgumentCaptor`で取得して検証する。モックの戻り値をそのまま検証すると、サービスの処理内容に関係なく成功してしまうため行わない
- **Controllerテスト**: `ExpenseService`を`@MockitoBean`でモック化する。入力値エラーのケースでは`verifyNoInteractions(expenseService)`で、サービス層が呼ばれる前に検証が止まることを確認する
- **入力値検証のテストはServiceテストに書かない**: Bean Validationは`@Valid`によりController層で実行されるため、Serviceを直接呼んでも検証は行われない

### 5.2 取得（Retrieve）

#### テストケース一覧

| ID | 入力 | 期待結果 | テスト技法 |
|---|-----|--------|----------|
| TC-R-001 | 存在するID | ステータスコード200、経費情報返却 | 正常系 |
| TC-R-002 | 存在しないID | ステータスコード404 | エラーケース |
| TC-R-003 | IDが0以下（0、-1） | ステータスコード404 | 境界値 |
| TC-R-004 | 各ステータスの経費取得 | ステータスに関係なく返却 | 状態遷移テスト |

**TC-R-003の補足**: IDは1から自動採番されるため、0以下のIDは「存在しないリソース」として扱う。要件定義4.2.2・OpenAPIとも取得時のエラーは404のみ定義しており、IDの範囲チェック（400）は行わない。

#### テスト実装例

```java
@Test
void getExpenseByValidId() {
    // Given: 存在する経費
    Expense saved = repository.save(createExpense());
    
    // When: 取得
    Expense retrieved = expenseService.getExpenseById(saved.getId());
    
    // Then: 同じ経費が返却
    assertThat(retrieved).isEqualTo(saved);
}

@Test
void getExpenseByNonExistentId() {
    // When/Then: 見つからない例外（404 Not Found）
    assertThatThrownBy(() -> expenseService.getExpenseById(999L))
            .isInstanceOf(ExpenseNotFoundException.class)
            .hasMessageContaining("not found");
}
```

### 5.3 編集（Update）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-U-001 | 金額=200.00, カテゴリ="食事" | DRAFT | ステータスコード200、更新成功 | 正常系 |
| TC-U-002 | 金額=200.00 | SUBMITTED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-U-003 | 金額=200.00 | APPROVED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-U-004 | 金額=0 | DRAFT | ステータスコード400、無効な値 | 同値分割 |
| TC-U-005 | 金額=0.01, カテゴリ="a"×64 | DRAFT | ステータスコード200、境界値で成功 | 境界値 |

#### テスト実装例

```java
@Test
void updateExpenseInDraftStatus() {
    // Given: DRAFT状態の経費
    Expense expense = expenseService.createExpense(
            new CreateExpenseRequest(
                    new BigDecimal("100.00"),
                    "交通費",
                    null
            )
    );
    
    // When: 編集
    UpdateExpenseRequest request = new UpdateExpenseRequest(
            new BigDecimal("200.00"),
            "食事",
            "Updated"
    );
    Expense updated = expenseService.updateExpense(expense.getId(), request);
    
    // Then: 更新された
    assertThat(updated)
            .hasFieldOrPropertyWithValue("amount", new BigDecimal("200.00"))
            .hasFieldOrPropertyWithValue("category", "食事")
            .hasFieldOrPropertyWithValue("status", ExpenseStatus.DRAFT);
}

@Test
void updateExpenseInSubmittedStatusThrowsError() {
    // Given: SUBMITTED状態の経費
    Expense expense = createAndSubmitExpense();
    
    // When/Then: 状態遷移エラー（409）
    assertThatThrownBy(() -> expenseService.updateExpense(
            expense.getId(),
            new UpdateExpenseRequest(new BigDecimal("200.00"), null, null)
    ))
            .isInstanceOf(InvalidStateTransitionException.class)
            .hasMessageContaining("Cannot update expense");
}
```

### 5.4 削除（Delete）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-D-001 | 有効なID | DRAFT | ステータスコード204、削除成功 | 正常系 |
| TC-D-002 | 有効なID | REJECTED | ステータスコード204、削除成功 | 正常系 |
| TC-D-003 | 有効なID | SUBMITTED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-D-004 | 有効なID | APPROVED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-D-005 | 存在しないID | - | ステータスコード404 | エラーケース |

### 5.5 申請（Submit）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-S-001 | 有効なID | DRAFT | ステータスコード200、SUBMITTED | 正常系 |
| TC-S-002 | 有効なID | SUBMITTED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-S-003 | 有効なID | APPROVED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-S-004 | 存在しないID | - | ステータスコード404 | エラーケース |

### 5.6 承認（Approve）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-A-001 | 有効なID | SUBMITTED | ステータスコード200、APPROVED | 正常系 |
| TC-A-002 | 有効なID | DRAFT | ステータスコード409、拒否 | 状態遷移エラー |
| TC-A-003 | 有効なID | APPROVED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-A-004 | 有効なID | REJECTED | ステータスコード409、拒否 | 状態遷移エラー |
| **TC-A-005** | **承認後に編集** | **APPROVED** | **ステータスコード409、拒否** | **不変性確認** |

**注**: TC-A-005は重要。APPROVED状態の経費が本当に変更不可かを確認。

#### テスト実装例

```java
@Test
void approveExpenseInSubmittedStatus() {
    // Given: SUBMITTED状態の経費
    Expense expense = createAndSubmitExpense();
    
    // When: 承認
    Expense approved = expenseService.approveExpense(expense.getId());
    
    // Then: APPROVEDに遷移
    assertThat(approved.getStatus()).isEqualTo(ExpenseStatus.APPROVED);
}

@Test
void cannotUpdateApprovedExpense() {
    // Given: APPROVED状態の経費
    Expense expense = createAndApproveExpense();
    
    // When/Then: 編集拒否（409 Conflict）- 承認済み経費は不変
    assertThatThrownBy(() -> expenseService.updateExpense(
            expense.getId(),
            new UpdateExpenseRequest(new BigDecimal("200.00"), null, null)
    ))
            .isInstanceOf(InvalidStateTransitionException.class)
            .hasMessageContaining("Cannot update expense");
}

@Test
void cannotDeleteApprovedExpense() {
    // Given: APPROVED状態の経費
    Expense expense = createAndApproveExpense();
    
    // When/Then: 削除拒否（409 Conflict）- 承認済み経費は不変
    assertThatThrownBy(() -> expenseService.deleteExpense(expense.getId()))
            .isInstanceOf(InvalidStateTransitionException.class)
            .hasMessageContaining("Cannot delete expense");
}

@Test
void cannotApproveApprovedExpense() {
    // Given: APPROVED状態の経費
    Expense expense = createAndApproveExpense();
    
    // When/Then: 再度の承認拒否（409 Conflict）- 状態遷移エラー
    assertThatThrownBy(() -> expenseService.approveExpense(expense.getId()))
            .isInstanceOf(InvalidStateTransitionException.class)
            .hasMessageContaining("Cannot approve expense");
}
```

### 5.7 却下（Reject）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-RJ-001 | 有効なID | SUBMITTED | ステータスコード200、REJECTED | 正常系 |
| TC-RJ-002 | 有効なID | DRAFT | ステータスコード409、拒否 | 状態遷移エラー |
| TC-RJ-003 | 却下→下書き戻し→再申請 | REJECTED | ステータスコード200（再利用可） | ワークフロー |

### 5.8 下書き戻し（Revert）

#### テストケース一覧

| ID | 入力 | 前提状態 | 期待結果 | テスト技法 |
|---|-----|--------|--------|----------|
| TC-RV-001 | 有効なID | REJECTED | ステータスコード200、DRAFT | 正常系 |
| TC-RV-002 | 有効なID | DRAFT | ステータスコード409、拒否 | 状態遷移エラー |
| TC-RV-003 | 有効なID | SUBMITTED | ステータスコード409、拒否 | 状態遷移エラー |
| TC-RV-004 | 有効なID | APPROVED | ステータスコード409、拒否 | 状態遷移エラー |

### 5.9 エラー処理（共通）

すべてのエンドポイントに共通するエラー処理。Controllerテスト（`@WebMvcTest`）で検証し、Problem Details形式（`type`=`about:blank`、日本語の`title`、`instance`=リクエストURI）であることも確認する。

| ID | 入力 | 期待結果 | テスト技法 |
|---|-----|--------|----------|
| TC-E-001 | JSONとして解析できないボディ（例: `{"amount": `） | ステータスコード400、detail「リクエストボディの形式が不正です」、Serviceが呼ばれない | エラーケース |
| TC-E-002 | 型を変換できない値（例: `"amount": "abc"`） | ステータスコード400、Serviceが呼ばれない | エラーケース |
| TC-E-003 | サポートしないHTTPメソッド（例: `PATCH /api/expenses`） | ステータスコード405 | エラーケース |
| TC-E-004 | Content-Typeが`text/plain` | ステータスコード415 | エラーケース |
| TC-E-005 | 存在しないURL（例: `GET /api/unknown`） | ステータスコード404 | エラーケース |
| TC-E-006 | 予期しない例外（Serviceが例外を送出） | ステータスコード500、detail「予期しないエラーが発生しました」、例外メッセージを含まない | エラーケース |
| TC-E-007 | 数値でないパスパラメータ（例: `GET /api/expenses/abc`） | ステータスコード400、detail「パラメータ id の値 abc が不正です」 | エラーケース |

**TC-E-007の実装時期**: パスパラメータを受け取るエンドポイントが未実装のため、取得機能（GET /api/expenses/{id}）の実装時に追加する。

---

## 6. エンドツーエンドテスト（統合テスト）

実際の業務フローをシミュレートしたテストケース。

### 6.1 ワークフロー1: 正常系（作成→申請→承認）

```java
@Test
void fullWorkflowDraftToApproved() {
    // Given: 新規経費作成
    Expense expense = expenseService.createExpense(
            new CreateExpenseRequest(
                    new BigDecimal("1500.50"),
                    "交通費",
                    "Train to Tokyo"
            )
    );
    assertThat(expense.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    
    // When: 申請
    Expense submitted = expenseService.submitExpense(expense.getId());
    assertThat(submitted.getStatus()).isEqualTo(ExpenseStatus.SUBMITTED);
    
    // When: 承認
    Expense approved = expenseService.approveExpense(submitted.getId());
    assertThat(approved.getStatus()).isEqualTo(ExpenseStatus.APPROVED);
    
    // Then: 承認後は変更不可
    assertThatThrownBy(() -> expenseService.updateExpense(
            approved.getId(),
            new UpdateExpenseRequest(new BigDecimal("2000.00"), null, null)
    ))
            .isInstanceOf(InvalidStateTransitionException.class);
}
```

### 6.2 ワークフロー2: 却下と再申請（作成→申請→却下→下書き戻し→再申請→承認）

```java
@Test
void fullWorkflowWithRejectionAndResubmit() {
    // Given: 経費作成
    Expense expense = expenseService.createExpense(
            new CreateExpenseRequest(
                    new BigDecimal("1500.50"),
                    "交通費",
                    null
            )
    );
    
    // When: 申請
    Expense submitted = expenseService.submitExpense(expense.getId());
    
    // When: 却下
    Expense rejected = expenseService.rejectExpense(submitted.getId());
    assertThat(rejected.getStatus()).isEqualTo(ExpenseStatus.REJECTED);
    
    // When: 下書き戻し
    Expense reverted = expenseService.revertExpenseToDraft(rejected.getId());
    assertThat(reverted.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    
    // When: 編集
    Expense updated = expenseService.updateExpense(
            reverted.getId(),
            new UpdateExpenseRequest(new BigDecimal("2000.00"), "食事", "Updated")
    );
    assertThat(updated.getAmount()).isEqualByComparingTo(new BigDecimal("2000.00"));
    
    // When: 再申請
    Expense resubmitted = expenseService.submitExpense(updated.getId());
    
    // When: 承認
    Expense approved = expenseService.approveExpense(resubmitted.getId());
    assertThat(approved.getStatus()).isEqualTo(ExpenseStatus.APPROVED);
}
```

---

## 7. テスト実装上のベストプラクティス

### 7.1 テストメソッド命名規則

```
test<操作><入力条件><期待結果>
例：testCreateExpenseWithValidAmountAndCategory_ReturnsExpenseWithDraftStatus
短縮版：testCreateExpenseWithValidAmount
```

### 7.2 Given-When-Then パターン

```java
@Test
void testExampleMethod() {
    // Given: テスト前提条件
    Expense expense = createExpense();
    
    // When: 実行する操作
    Expense updated = expenseService.updateExpense(...);
    
    // Then: 期待結果の確認
    assertThat(updated).hasFieldOrPropertyWithValue(...);
}
```

### 7.3 AssertJ の活用

```java
// AssertJ による流暢なアサーション
assertThat(expense)
        .isNotNull()
        .hasFieldOrPropertyWithValue("status", ExpenseStatus.DRAFT)
        .hasFieldOrPropertyWithValue("amount", new BigDecimal("100.50"));

assertThatThrownBy(() -> expenseService.updateExpense(...))
        .isInstanceOf(InvalidStateTransitionException.class)
        .hasMessageContaining("Cannot update");
```

### 7.4 テストデータの生成（ファクトリメソッド）

```java
private Expense createExpense() {
    return new Expense(
            new BigDecimal("100.00"),
            "交通費",
            "Test",
            ExpenseStatus.DRAFT,
            LocalDateTime.now(FIXED_CLOCK),
            LocalDateTime.now(FIXED_CLOCK)
    );
}

private Expense createAndSubmitExpense() {
    Expense expense = createExpense();
    expense.setStatus(ExpenseStatus.SUBMITTED);
    return repository.save(expense);
}
```

### 7.5 Mockito の活用（依存性をモック）

```java
@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-13T10:30:00Z"), ZoneOffset.UTC);

    @Mock
    private ExpenseRepository expenseRepository;

    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        // @InjectMocksはモック以外（固定Clock）を注入できないため、コンストラクタで生成する
        expenseService = new ExpenseService(expenseRepository, FIXED_CLOCK);
    }

    @Test
    void testCreateExpenseSetsDraftStatus() {
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        expenseService.createExpense(
                new CreateExpenseRequest(new BigDecimal("100.50"), "交通費", null));

        // saveに渡された値を検証する（モックの戻り値を検証しない）
        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    }
}
```

**注意**: `Clock`を`@Mock`にすると`getZone()`がnullを返し、`LocalDateTime.now(clock)`で`NullPointerException`となる。`Clock`は値オブジェクトとして`Clock.fixed(...)`を使う。

---

## 8. テスト環境・ツール

### 8.1 テストフレームワーク・ライブラリ

| ツール | 用途 | 組み込み状況 |
|-------|------|-----------|
| JUnit 5 | テスティングフレームワーク | ✓ Spring Boot親で管理 |
| Mockito | モック・スパイ | ✓ Spring Boot親で管理 |
| AssertJ | アサーション | ✓ Spring Boot親で管理 |
| MockMvc | REST APIテスト | ✓ spring-boot-starter-webmvc-test |
| @SpringBootTest | 統合テスト | ✓ Spring Boot標準 |

### 8.2 テスト実行コマンド

```bash
# すべてのテストを実行
./mvnw test

# 特定のクラスのテストを実行
./mvnw test -Dtest=ExpenseServiceTest

# 特定のメソッドのテストを実行
./mvnw test -Dtest=ExpenseServiceTest#testCreateExpense
```

### 8.3 カバレッジ確認

JaCoCoはテスト実行時に自動でカバレッジを計測し、`test`フェーズの完了時にレポートを生成する。カバレッジ専用のコマンドは不要。

```bash
# テスト実行（カバレッジ計測とレポート生成を含む）
./mvnw clean test
```

| 出力 | 用途 |
|------|------|
| `target/site/jacoco/index.html` | ブラウザで開いて閲覧する |
| `target/site/jacoco/jacoco.xml` | CIのカバレッジ集計ツールに渡す |

Lombokの生成コードは`lombok.config`の設定により計測対象から除外される。

### 8.4 CIでのテスト実行

GitHub Actions（`.github/workflows/ci.yml`）が、mainへのPR作成・更新時とmainへのpush時に`./mvnw verify`を実行する。CIの成功はmainへのマージ条件である。

実行結果は成否に関わらず、ワークフロー実行画面のArtifactsに14日間保存される。

| Artifact名 | 内容 |
|------|------|
| `test-results` | `target/surefire-reports/`（テスト結果） |
| `coverage-report` | `target/site/jacoco/`（カバレッジレポート） |

---

## 9. カバレッジ

カバレッジの数値目標は設定しない（CLAUDE.md「テストケース数やカバレッジの数値自体を達成目標としない」）。必要なテストは業務ルールとリスクを起点に設計する。

### 9.1 カバレッジの活用方法

- **目標化しない**: 数値を達成すること自体が目的でない
- **未検証コード発見**: JaCoCoレポートで、テストされていないコードを特定
- **リスク評価**: ビジネスロジックが十分にテストされているか確認
- **改善指針**: カバレッジ低い部分にテストを追加

---

## 10. テスト実装の進め方（TDD）

### 10.1 実装順序（1操作ごと）

```
1. テストケースを定義（テスト設計書から選択）
2. テストコードを実装（Red - 失敗する）
3. 最小限の実装コードを実装（Green - 成功する）
4. コードを改善（Refactor）
5. 次のテストケースへ
```

### 10.2 実装の単位

**推奨**: 1つの操作（Create、Submit等）ごとに、全テストケースを実装。

**理由**:
- 完全性の保証（全パターンをカバー）
- リグレッション防止（後の変更で動作確認）

---

## 11. テスト実装時の注意点

### 11.1 テストの独立性

```java
@Test
void test1() {
    expenseService.createExpense(...);
    // ここで作成した経費は、test2に影響しない
}

@Test
void test2() {
    // test1の結果に依存しない（各テストは独立）
    expenseService.createExpense(...);
}
```

### 11.2 テストデータの清潔性

```java
@BeforeEach
void setUp() {
    // 各テスト実行前に初期化
    repository.deleteAll();
}

@AfterEach
void tearDown() {
    // 各テスト実行後にクリーンアップ
    repository.deleteAll();
}
```

### 11.3 状態遷移の検証

```java
// 重要: 状態遷移が正しくなされたか確認
@Test
void verifyStateTransition() {
    Expense initial = createExpense();
    assertThat(initial.getStatus()).isEqualTo(ExpenseStatus.DRAFT);
    
    Expense submitted = expenseService.submitExpense(initial.getId());
    assertThat(submitted.getStatus()).isEqualTo(ExpenseStatus.SUBMITTED);
}
```

---

**作成日**: 2026-12-12  
**更新日**: 2026-12-13（新規作成のテストケース追加・テストレベル割り当て、Serviceテストの実装方針を修正。TC-R-003の期待結果を404に修正。エラー処理の共通テストケースTC-E-001〜007を追加。Repositoryテストを作成しない判断と理由を追記）  
**バージョン**: 1.2
