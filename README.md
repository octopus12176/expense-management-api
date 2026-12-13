# 経費管理 REST API

[![CI](https://github.com/octopus12176/expense-management-api/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/octopus12176/expense-management-api/actions/workflows/ci.yml)

経費の登録から申請・承認・却下・差し戻しまでのワークフローを扱う REST API です。Java 25 / Spring Boot 4 で構築しています。

## 目次

- [プロジェクト概要](#プロジェクト概要)
- [実装状況](#実装状況)
- [主要な業務ルール](#主要な業務ルール)
- [使用技術と選定理由](#使用技術と選定理由)
- [アーキテクチャ](#アーキテクチャ)
- [セットアップ・起動](#セットアップ起動)
- [API仕様・Swagger UI](#api仕様swagger-ui)
- [テスト・カバレッジ](#テストカバレッジ)
- [CI・品質管理](#ci品質管理)
- [Claude Code を活用した開発プロセス](#claude-code-を活用した開発プロセス)
- [関連ドキュメント](#関連ドキュメント)

## プロジェクト概要

### 開発目的

事業会社への転職に向けたポートフォリオです。機能の多さではなく、次の点を重視しています。

- 要件定義 → API 設計 → 詳細設計 → テスト設計 → 実装という工程を、成果物を残しながら進めること
- 設計判断について、採用理由と検討した代替案を記録すること
- 業務ルールを起点にテストを設計し、CI で品質を継続的に確認すること
- AI（Claude Code）が生成したコードや設計を、人間がレビュー・検証しながら開発を進めること

### スコープ

経費の CRUD と状態遷移（申請・承認・却下・下書きへの差し戻し）を対象とします。認証・認可、クラウドインフラ、フロントエンド、CD はスコープ外です。動作確認はローカル環境で行う前提です。

## 実装状況

API 仕様（[openapi.yaml](openapi.yaml)）は全操作について設計済みです。実装は機能単位で進めており、現在は経費登録のみ実装済みです。

| メソッド | パス | 操作 | 状況 |
|---|---|---|---|
| POST | `/api/expenses` | 経費の登録 | ✅ 実装済み |
| GET | `/api/expenses/{id}` | 経費の取得 | 設計済み・未実装 |
| PUT | `/api/expenses/{id}` | 経費の編集 | 設計済み・未実装 |
| DELETE | `/api/expenses/{id}` | 経費の削除 | 設計済み・未実装 |
| POST | `/api/expenses/{id}/submit` | 申請 | 設計済み・未実装 |
| POST | `/api/expenses/{id}/approve` | 承認 | 設計済み・未実装 |
| POST | `/api/expenses/{id}/reject` | 却下 | 設計済み・未実装 |
| POST | `/api/expenses/{id}/revert` | 下書きへの差し戻し | 設計済み・未実装 |

共通のエラーハンドリング（RFC 9457 Problem Details 形式での 400 / 404 / 405 / 415 / 500 の返却）は実装済みです。

## 主要な業務ルール

詳細は [docs/requirements.md](docs/requirements.md) を参照してください。ここでは設計上のポイントのみ示します。

### 状態遷移

```mermaid
stateDiagram-v2
    [*] --> DRAFT: 登録
    DRAFT --> SUBMITTED: 申請
    SUBMITTED --> APPROVED: 承認
    SUBMITTED --> REJECTED: 却下
    REJECTED --> DRAFT: 差し戻し
    APPROVED --> [*]
```

- **承認済みの経費は変更不可**: 監査対応を想定し、APPROVED になった経費は編集・削除・差し戻しができない
- **編集は DRAFT のみ、削除は DRAFT / REJECTED のみ**
- 許可されていない状態での操作は `409 Conflict` を返す

### 金額・日時

- 金額は `BigDecimal` で扱い、浮動小数点型は使わない。JSON では精度を落とさないよう文字列で返す
- 範囲は `0 < amount ≤ 999,999,999.99`。小数第3位以下は銀行丸め（HALF_EVEN）で小数第2位に丸める
- 範囲チェックは**丸める前の値**に対して行う（例: `0.006` は丸めると `0.01` だが、入力値として 400 を返す）
- 日時は UTC で管理し、ISO 8601（`Z` 付き、秒単位）で返す

### エラーレスポンス

すべてのエラーは [RFC 9457 Problem Details](https://www.rfc-editor.org/rfc/rfc9457)（`application/problem+json`）で返します。クライアントの誤りに起因するエラーを 500 として返さないことを受入条件にしています。

## 使用技術と選定理由

バージョンの正本は [pom.xml](pom.xml) です。

| 分類 | 技術 | 選定理由 |
|---|---|---|
| 言語 | Java 25 | 最新の LTS。record やパターンマッチングなど、モダンな機能を必要な場面で使うため |
| フレームワーク | Spring Boot 4.2 | 事業会社の Java 開発で広く使われ、DI・トランザクション・テスト支援が揃っているため |
| 永続化 | Spring Data JPA / H2（インメモリ） | ローカルで外部ミドルウェアなしに動かせるため。スコープ外のインフラ構築を避ける |
| 入力値検証 | Bean Validation | 入力値検証を宣言的に記述し、業務ルールの検証（Service 層）と分離するため |
| API 仕様 | OpenAPI 3.1（手書き） | API First で開発し、仕様を実装より先に確定させるため |
| 仕様の閲覧 | Swagger UI（webjar） | 手書きの `openapi.yaml` をそのまま表示するため。springdoc はコードから仕様を生成し正本が二重になるため採用しない |
| テスト | JUnit Jupiter / Mockito / AssertJ / MockMvc | Spring Boot 標準のテスト構成。テストレベルごとに使い分ける |
| カバレッジ | JaCoCo | 未検証のコードを発見するため（数値目標は置かない） |
| ビルド | Maven Wrapper | 開発者・CI 間でビルドツールのバージョンを揃えるため |
| CI / 依存更新 | GitHub Actions / Dependabot | GitHub 上で完結し、PR ごとの自動検証と依存関係の更新を行うため |
| 補助 | Lombok | ボイラープレートを減らすため。生成コードはカバレッジ計測から除外している |

Swagger UI の方式選定で検討した代替案は [docs/architecture.md 2.3](docs/architecture.md#23-api仕様の閲覧swagger-ui) にまとめています。

## アーキテクチャ

学習用ポートフォリオとして過剰な設計を避け、シンプルな 3 層のレイヤードアーキテクチャを採用しています（DDD・Clean Architecture は採用しない）。

```
Controller（HTTP の入出力、入力値検証）
    ↓
Service（業務ルール、状態遷移、トランザクション）
    ↓
Repository（Spring Data JPA）
    ↓
H2 Database
```

### 主な設計判断

| 判断 | 理由 |
|---|---|
| 入力値検証は Controller 層（`@Valid`）、業務ルールは Service 層で行う | 「値として正しいか」と「業務として許されるか」の責務を分けるため |
| 現在時刻は `Clock` を注入して取得する | テストで時刻を固定できるようにするため。JPA のライフサイクルフックは Clock を注入できないため採用しない |
| 例外ハンドラーは `ResponseEntityExceptionHandler` を継承する | 継承しないと Spring MVC 標準の例外（JSON 形式不正、405、415 など）まで 500 として処理されるため |
| 状態遷移の検証は Service 層に置く | 業務ルールを一か所に集約し、単体テストで検証しやすくするため |

詳細と代替案は [docs/architecture.md](docs/architecture.md) を参照してください。

### ディレクトリ構成

```
.
├── openapi.yaml                    # API 仕様の正本
├── docs/                           # 要件定義・設計書・テスト設計書
├── .github/
│   ├── workflows/ci.yml            # CI
│   └── dependabot.yml              # 依存関係の自動更新
└── src/
    ├── main/
    │   ├── java/com/example/expense/
    │   │   ├── config/             # Bean 定義（Clock）
    │   │   ├── controller/         # REST エンドポイント、例外ハンドラー
    │   │   ├── domain/             # エンティティ、ステータス列挙型
    │   │   ├── dto/                # リクエスト / レスポンス
    │   │   ├── exception/          # 独自例外
    │   │   ├── repository/         # JPA リポジトリ
    │   │   └── service/            # 業務ロジック
    │   └── resources/
    │       └── static/swagger-ui.html
    └── test/java/com/example/expense/
        ├── controller/             # API テスト（MockMvc）
        ├── service/                # ユニットテスト（Mockito）
        └── integration/            # 統合テスト（@SpringBootTest）
```

## セットアップ・起動

### 前提

- JDK 25

Maven は Maven Wrapper（`./mvnw`）が自動で取得するため、インストールは不要です。

### 起動

```bash
git clone https://github.com/octopus12176/expense-management-api.git
cd expense-management-api
./mvnw spring-boot:run
```

`http://localhost:8080` で起動します。データベースはインメモリの H2 のため、停止するとデータは消えます。

### 動作確認

```bash
curl -i -X POST http://localhost:8080/api/expenses \
  -H "Content-Type: application/json" \
  -d '{"amount": "1500.50", "category": "交通費", "description": "Train fare"}'
```

```http
HTTP/1.1 201
Content-Type: application/json

{"id":1,"amount":"1500.50","category":"交通費","description":"Train fare","status":"DRAFT","createdAt":"2026-12-13T05:00:00Z","updatedAt":"2026-12-13T05:00:00Z"}
```

入力値が不正な場合は Problem Details 形式で 400 を返します。

```bash
curl -s -X POST http://localhost:8080/api/expenses \
  -H "Content-Type: application/json" \
  -d '{"amount": "0", "category": "交通費"}'
```

```json
{"detail":"amount: 金額は0より大きくしてください","instance":"/api/expenses","status":400,"title":"不正なリクエスト","type":"about:blank"}
```

## API仕様・Swagger UI

API 仕様の正本はリポジトリ直下の [openapi.yaml](openapi.yaml) です。仕様を先に確定させ、実装とテストを仕様に合わせる API First で開発しています。

アプリケーションの起動後、ブラウザで次の URL を開くと Swagger UI で仕様を閲覧できます。

- http://localhost:8080/swagger-ui.html

ビルド時に `openapi.yaml` を静的リソースへコピーして表示しているため、コードから仕様を自動生成していません。「Try it out」からリクエストを送れますが、[未実装の操作](#実装状況)は 404 になります。Swagger UI は仕様の閲覧手段であり、実装が仕様に準拠していることはテストで確認します。

## テスト・カバレッジ

テスト戦略とテストケースは [docs/test-plan.md](docs/test-plan.md) を参照してください。

### 実行方法

```bash
# テスト（カバレッジレポートの生成を含む）
./mvnw test

# ビルド全体の検証（CI と同じ）
./mvnw clean verify
```

### テストレベル

| レベル | クラス | ツール | 主な検証内容 |
|---|---|---|---|
| ユニット | `ExpenseServiceTest` | JUnit / Mockito | 金額の丸め、初期状態、Clock による日時設定 |
| API | `ExpenseControllerTest` | MockMvc | ステータスコード、入力値検証、Problem Details の形式 |
| 統合 | `ExpenseIntegrationTest` | `@SpringBootTest` | リクエストから DB 保存までの一連の流れ |

### テスト設計の方針

- **仕様起点**: 要件定義の業務ルールと受入条件からテストケースを導く。テストを通すために仕様を変えない
- **テスト技法**: 同値分割・境界値分析（金額 `0.01` / `999999999.99`、カテゴリ 64 文字など）を用いる。金額の丸めのように入力と期待値の組が多いものはパラメータ化テストにする
- **独立性**: 各テストは実行順序に依存せず単独で実行できるようにする

### カバレッジ

JaCoCo がテスト実行時にカバレッジを計測し、`target/site/jacoco/index.html` にレポートを出力します。カバレッジは未検証のコードを見つけるために使い、数値自体を目標にはしていません。Lombok の生成コードは [lombok.config](lombok.config) の設定で計測対象から除外しています。

## CI・品質管理

### CI（GitHub Actions）

[.github/workflows/ci.yml](.github/workflows/ci.yml) で、main への PR の作成・更新時と main への push 時に `./mvnw verify` を実行します。

- **サプライチェーン対策**: アクションはタグではなくコミット SHA で固定（更新は Dependabot が行う）
- **最小権限**: `GITHUB_TOKEN` の権限は `contents: read` のみ
- **失敗時の調査**: テストが失敗してもカバレッジレポートを生成し、テスト結果とともに Artifacts に 14 日間保存

### ブランチ保護

main ブランチには GitHub の Ruleset を設定しています。

- 変更は PR 経由のみ（直接 push 不可）
- CI（`build` ジョブ）の成功がマージの条件
- force push とブランチの削除を禁止

### 依存関係の更新

[Dependabot](.github/dependabot.yml) が Maven の依存関係と GitHub Actions を毎週チェックし、更新の PR を作成します。更新も CI を通過したうえでマージします。

CD（自動デプロイ）はスコープ外のため構築していません。

## Claude Code を活用した開発プロセス

本プロジェクトは Claude Code と協働して開発しています。AI にコードを書かせることではなく、**AI の出力を人間が検証し、判断の責任を持つ開発プロセス**を身につけることを目的にしています。

### CLAUDE.md による作業ルールの定義

[CLAUDE.md](CLAUDE.md) に、技術スタック・スコープ・設計方針と、AI が守る作業ルールを定義しています。主なルールは次のとおりです。

- 変更前に実装計画と変更対象ファイルを提示し、承認を得てから作業する
- 不明確な仕様は推測せず確認する。仕様間の不一致は勝手に解決しない
- 指示されていない機能や変更を追加しない
- テストを通すために期待値や仕様を変更しない
- 実行していない検証を成功したと報告しない

### 工程ごとの承認

要件定義 → API 設計 → 詳細設計 → テスト設計 → 実装 → CI 構築 → README 整備の各工程で、成果物を利用者（筆者）がレビューし、承認してから次へ進めています。実装も機能単位の小さなブランチと PR に分けています。

### AI の出力を検証した例

| 内容 | 対応 |
|---|---|
| 例外ハンドラーが Spring MVC 標準の例外まで捕捉し、JSON 形式不正などのクライアントエラーが 500 になっていた | `ResponseEntityExceptionHandler` を継承する形に修正し、400 / 405 / 415 のテストを追加（PR #3） |
| テスト設計書で、ID が 0 以下の取得の期待結果が 400 となっており、要件定義・API 仕様（404 のみ定義）と食い違っていた | 正本である要件定義・API 仕様に合わせてテスト設計書を 404 に修正（PR #2） |
| Swagger UI の導入方法として springdoc が候補に挙がった | 設定で自動生成のみを無効化できるか実際に動かして確認し、Swagger UI まで無効化されることを確かめたうえで不採用とした（[docs/architecture.md 2.3](docs/architecture.md#23-api仕様の閲覧swagger-ui)） |

## 関連ドキュメント

| ドキュメント | 内容 |
|---|---|
| [docs/requirements.md](docs/requirements.md) | 業務要件・業務ルール・受入条件 |
| [openapi.yaml](openapi.yaml) | API 仕様（正本） |
| [docs/architecture.md](docs/architecture.md) | アーキテクチャ・設計判断と代替案 |
| [docs/test-plan.md](docs/test-plan.md) | テスト戦略・テストケース |
| [CLAUDE.md](CLAUDE.md) | 開発方針と Claude Code の作業ルール |
