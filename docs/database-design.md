# データベース設計書

最終更新日：2026/12/31

## 1. 概要

本アプリケーションではMySQLを使用する。ローカル環境で開発し、将来的にはAWS RDS for MySQLへの移行を想定する。

本書は現時点のアプリケーション実装に基づく論理設計を示す。物理的な型、制約、インデックスの詳細は実DBのDDLで最終確認する。

### 1.1 使用テーブル

| テーブル名 | 内容                       |
| ---------- | -------------------------- |
| users      | ログインユーザー情報・権限 |
| tasks      | 親タスク情報               |
| sub_tasks  | 小タスク情報               |

### 1.2 設計方針

- ユーザーとタスクの所有関係を保持し、初期段階では管理者1名で運用する。
- 未ログインの閲覧者もタスクの閲覧・応援ができる。
- 管理者のみ親タスク・小タスクの登録、編集、削除、完了状態変更を行える。
- 応援数は親タスクごとに保存する。
- 進捗率と期限切れ状態は保存せず、必要に応じて計算する。
- 画像ファイルはDBに保存しない。

## 2. ER図

```mermaid
erDiagram
    users ||--o{ tasks : owns
    tasks ||--o{ sub_tasks : contains
    users {
        BIGINT id PK
        VARCHAR username UK
        VARCHAR email UK
        VARCHAR password_hash
        ENUM role
        BOOLEAN enabled
        DATETIME created_at
        DATETIME updated_at
    }
    tasks {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR task_name
        ENUM priority
        DATETIME deadline
        TEXT description
        BOOLEAN completed
        DATETIME completed_at
        INT cheer_count
        DATETIME created_at
        DATETIME updated_at
    }
    sub_tasks {
        BIGINT id PK
        BIGINT task_id FK
        VARCHAR task_name
        BOOLEAN completed
        INT sort_order
        DATETIME created_at
        DATETIME updated_at
    }
```

ENUMはJavaの列挙型を文字列として永続化する設計を示す。実際のMySQL型はDDLで確認する。

## 3. テーブル定義

以下の型はEntityの定義を基準とした設計値である。BOOLEANはMySQLではTINYINT(1)相当となる場合があり、DATETIMEの小数秒精度も実DDLに従う。

### 3.1 users（ユーザー）

| カラム名      | データ型     | NULL許可 | キー   | 説明                     |
| ------------- | ------------ | -------- | ------ | ------------------------ |
| id            | BIGINT       | 不可     | PK     | ユーザーID（自動採番）   |
| username      | VARCHAR(50)  | 不可     | UNIQUE | ログインユーザー名       |
| email         | VARCHAR(255) | 可       | UNIQUE | メールアドレス           |
| password_hash | VARCHAR(255) | 不可     |        | ハッシュ化したパスワード |
| role          | ENUM相当     | 不可     |        | 権限                     |
| enabled       | BOOLEAN      | 不可     |        | アカウント有効状態       |
| created_at    | DATETIME     | 不可     |        | 登録日時                 |
| updated_at    | DATETIME     | 不可     |        | 更新日時                 |

**権限（role）**

| 値    | 内容         |
| ----- | ------------ |
| ADMIN | 管理者       |
| USER  | 一般ユーザー |

- 初期状態では管理者アカウントを1件登録する。
- usernameをログイン時の識別子とする。
- emailは将来の拡張用とし、NULLを許可する。
- パスワードはBCryptでハッシュ化し、平文を保存しない。
- enabledのアプリケーション初期値はtrueとし、falseの場合はログインを許可しない。
- 一般閲覧者のアカウント登録は不要とする。

### 3.2 tasks（親タスク）

| カラム名     | データ型     | NULL許可 | キー | 説明                          |
| ------------ | ------------ | -------- | ---- | ----------------------------- |
| id           | BIGINT       | 不可     | PK   | タスクID（自動採番）          |
| user_id      | BIGINT       | 不可     | FK   | 所有ユーザーID                |
| task_name    | VARCHAR(200) | 不可     |      | タスク名（入力上限50文字）    |
| priority     | ENUM相当     | 不可     |      | 優先度                        |
| deadline     | DATETIME     | 不可     |      | 締切日時                      |
| description  | TEXT         | 可       |      | タスク説明（入力上限500文字） |
| completed    | BOOLEAN      | 不可     |      | 完了状態                      |
| completed_at | DATETIME     | 可       |      | 完了日時                      |
| cheer_count  | INT          | 不可     |      | 応援数                        |
| created_at   | DATETIME     | 不可     |      | 登録日時                      |
| updated_at   | DATETIME     | 不可     |      | 更新日時                      |

**優先度（priority）**

| 値  | 内容 |
| --- | ---- |
| H   | 高   |
| M   | 中   |
| L   | 低   |

**アプリケーション初期値**

- completed：false
- completed_at：NULL
- cheer_count：0

**設計方針**

- user_idで所有者を識別する。
- タスク名のDB上の長さとフォームの入力上限を区別する。
- deadlineには日付と時刻を保存し、時刻省略時は23:59とする。
- 完了時にcompleted_atを記録し、未完了に戻した場合はNULLとする。
- 応援数は完了・期限切れ後も保持する。

### 3.3 sub_tasks（小タスク）

| カラム名   | データ型    | NULL許可 | キー | 説明                   |
| ---------- | ----------- | -------- | ---- | ---------------------- |
| id         | BIGINT      | 不可     | PK   | 小タスクID（自動採番） |
| task_id    | BIGINT      | 不可     | FK   | 親タスクID             |
| task_name  | VARCHAR(50) | 不可     |      | 小タスク名             |
| completed  | BOOLEAN     | 不可     |      | 完了状態               |
| sort_order | INT         | 不可     |      | 表示順                 |
| created_at | DATETIME    | 不可     |      | 登録日時               |
| updated_at | DATETIME    | 不可     |      | 更新日時               |

**アプリケーション初期値**

- completed：false
- sort_order：登録時に既存の最大表示順を基準として設定する。

**設計方針**

- task_idによって親タスクと関連付ける。
- 1つの親タスクに複数の小タスクを登録できる。
- 小タスクの追加・削除・名称変更・完了状態変更に対応する。
- sort_orderの昇順で表示する。
- 小タスク名が50文字を超える場合は切り詰めず、保存を拒否する（[BUG-001](../../../Downloads/bug-report.md#bug-001)）。

## 4. テーブル間の関連

### 4.1 users と tasks

1人のユーザーが複数の親タスクを所有できる。

- users.id：主キー
- tasks.user_id：外部キー
- JPAではTaskからUserへのManyToOne関連を使用する。

初期段階では管理者1名がすべてのタスクを管理する。ユーザーごとのアクセス分離は将来の拡張とする。

### 4.2 tasks と sub_tasks

1つの親タスクに複数の小タスクを登録できる。

- tasks.id：主キー
- sub_tasks.task_id：外部キー
- Task側はOneToMany、SubTask側はManyToOneを使用する。
- Task側のcascade = CascadeType.ALLおよびorphanRemoval = trueにより、親タスクの削除や関連から除外された小タスクの削除を管理する。
- @OrderBy("sortOrder ASC")により表示順を管理する。

## 5. 制約・インデックス

### 5.1 主キー

各テーブルのidを主キーとし、自動採番する。

### 5.2 外部キー

| テーブル  | カラム  | 参照先   | 削除方針                         |
| --------- | ------- | -------- | -------------------------------- |
| tasks     | user_id | users.id | 所有タスクの意図しない削除を防止 |
| sub_tasks | task_id | tasks.id | JPAによる連動削除                |

DBのON DELETE CASCADEとJPAのcascadeは別の仕組みである。DB側の削除ルールは実DDLで確認し、未確認のCASCADE制約を実装済みとはしない。

### 5.3 UNIQUE制約

| テーブル | カラム   | 内容                                 |
| -------- | -------- | ------------------------------------ |
| users    | username | ユーザー名の重複を禁止               |
| users    | email    | NULL以外のメールアドレスの重複を禁止 |

### 5.4 その他の制約

- priorityはH・M・L、roleはADMIN・USERを許容する。
- cheer_countは業務上0以上とする。DBのUNSIGNEDやCHECK制約の存在は前提としない。
- 親タスク名は50文字、説明は500文字、小タスク名は50文字を入力上限とする。
- 入力値の検証はサーバー側でも実施する。
- アプリケーションの初期値とDBのDEFAULT制約は区別する。

### 5.5 インデックス

| テーブル  | インデックス候補                       | 目的                     | 状況         |
| --------- | -------------------------------------- | ------------------------ | ------------ |
| users     | username（UNIQUE）                     | ログイン時の検索         | Entityで定義 |
| users     | email（UNIQUE）                        | 重複防止                 | Entityで定義 |
| tasks     | completed, priority, deadline          | 進行中タスクの検索       | 検討予定     |
| tasks     | completed, deadline                    | 期限切れタスクの検索     | 検討予定     |
| tasks     | completed, completed_at                | 完了タスクの検索         | 検討予定     |
| tasks     | user_id, completed, priority, deadline | 将来の所有者別検索       | 検討予定     |
| sub_tasks | task_id, sort_order                    | 小タスクの取得・並び替え | 検討予定     |

主キー・外部キー・UNIQUEに伴う実インデックスはSHOW INDEXで確認する。複合インデックスはページネーション実装後の検索条件とEXPLAINの結果を踏まえて採否を判断する。

## 6. データ管理・計算ルール

### 6.1 タスクの表示区分

| 区分     | 判定条件                                    |
| -------- | ------------------------------------------- |
| 進行中   | completed = false かつ deadline > 現在日時  |
| 期限切れ | completed = false かつ deadline <= 現在日時 |
| 完了済み | completed = true                            |

期限切れ状態は独立したカラムに保存しない。完了状態を優先して判定する。

### 6.2 進捗率

進捗率はDBに保存せず、小タスクの完了状況と親タスクの完了状態から計算する。

| 条件                   | 進捗率                      |
| ---------------------- | --------------------------- |
| 親タスクが完了済み     | 100%                        |
| 未完了かつ小タスク0件  | 0%                          |
| 未完了かつ小タスクあり | 完了小タスク数 ÷ 総数 × 100 |

進捗表示は5段階に換算する。小タスク0件の場合は除算を行わない。

### 6.3 親タスクの完了状態

- 小タスクが1件以上あり、すべて完了した場合は親タスクを自動完了する。
- 未完了の小タスクが存在する場合は親タスクを未完了にする。
- 小タスク0件の場合は管理者が親タスクを直接完了できる。
- 小タスクが存在する場合の親タスクの手動完了状態変更は拒否する。
- 小タスク操作に伴う親タスクの状態同期はService層で制御する。
- 最後の小タスクを削除した場合は親タスクを未完了に戻す。
- 完了状態を解除した場合はcompleted_atをNULLにする。

### 6.4 応援数

- cheer_countに親タスクごとの応援数を保存する。
- 応援要求が受理された場合は1加算する。
- 完了・期限切れタスクへの応援は画面とサーバーの両方で拒否する。
- 初期段階では応援者の識別・重複制御・個別応援履歴は実装しない。

### 6.5 応援数のアトミック更新

TaskRepositoryのJPQL更新処理で、現在のDB値に直接1を加算する。概念上のSQLは以下のとおりである（実行SQLそのものではない）。

```sql
UPDATE tasks
SET cheer_count = cheer_count + 1,
    updated_at = :now
WHERE id = :taskId
  AND completed = FALSE
  AND deadline > :now;
```

更新件数が0の場合は応援を拒否する。条件判定と加算を同一の更新文で実施し、読み出した応援数をJava側で加算して書き戻す方式を避ける。

### 6.6 同時更新時の整合性

タスク編集と応援が並行した場合、Hibernateの全カラム更新により古い応援数が書き戻される不具合が発生した（[BUG-006](../../../Downloads/bug-report.md#bug-006)）。

Task EntityにHibernateの@DynamicUpdateを付与し、変更された属性を中心にUPDATE文を生成することで、通常のタスク編集・完了処理が変更していない応援数を上書きする問題を修正した。

この変更に伴うDBスキーマ変更はない。@DynamicUpdateはあらゆる同時更新競合を防止するロック機構ではないため、将来の機能追加時には必要に応じて排他制御を検討する。

### 6.7 トランザクションと検証

- 更新処理はService層のトランザクションで管理する。
- 小タスクの変更と親タスクの状態同期を同じトランザクション内で行う。
- 応援のJPQL更新では永続化コンテキストの同期・クリアを考慮する。
- 同時応援、応援と編集、応援と完了の競合を自動テストで検証した。
- A-050〜A-053の4件を含む自動テスト64件が合格済みである。詳細は[テスト仕様書](test-specification.md)を参照する。

## 7. 画像ファイル管理

インコの画像はDBに保存せず、Spring Bootの静的ファイルとして管理する。

### 7.1 保存場所

```text
src/main/resources/static/images/birds/
```

### 7.2 画像管理方針

| 用途                 | ファイル名                                 |
| -------------------- | ------------------------------------------ |
| 通常・応援時の色変更 | blue.png, lavender.png, gray.png, mint.png |
| 完了済み             | happy.png                                  |
| 期限切れ             | sad.png                                    |

通常時の色変更はJavaScriptで候補を選択し、画像を事前読み込みして切り替える。画像の識別にDBカラムは使用しない。将来はS3・CloudFrontによる配信も検討する。

## 8. 文字コード・日時管理

| 項目                       | 設計値             |
| -------------------------- | ------------------ |
| データベース               | MySQL 8.4          |
| 文字コード                 | utf8mb4            |
| 照合順序                   | utf8mb4_0900_ai_ci |
| 日時型                     | DATETIME相当       |
| アプリケーションの日時基準 | Asia/Tokyo         |

登録・更新日時はアプリケーション側で管理する。DB・JDBC・JVMの日時設定が一致しているかは環境ごとに確認する。

## 9. 将来的な拡張

- ユーザーごとのタスク管理とアクセス制御
- 応援履歴を管理するcheer_logsテーブル
- 応援者の識別・重複制御
- メールアドレスを利用したパスワード再設定
- ユーザーごとの画像・表示設定
- ページネーション（進行中10件、期限切れ5件、完了済み5件を予定）
- 検索条件に合わせたインデックスの最適化

改善予定の詳細は[改善計画書](../../../Downloads/improvement-plan.md)を参照する。

## 10. データベース構築・運用方針

| 項目         | 開発環境                    | 自動テスト環境              |
| ------------ | --------------------------- | --------------------------- |
| DB           | ローカルMySQL 8.4           | ローカルMySQL 8.4           |
| DB名         | roadmap_db                  | roadmap_test_db             |
| ORM          | Spring Data JPA / Hibernate | Spring Data JPA / Hibernate |
| ddl-auto     | update                      | create-drop                 |
| 設定ファイル | application.properties      | application-test.properties |

- 自動テストではtestプロファイルを使用し、開発用DBと分離する。
- create-dropを使用するため、実行前に接続先がテスト用DBであることを確認する。
- 将来の本番環境はAWS RDS for MySQLを想定する。
- 本番環境では接続情報の外部管理、最小権限、バックアップ、スキーマ変更管理を検討し、DDL自動更新に依存しない運用を目指す。

## 11. 物理設計の確認項目

実装と実DBの差異を確認するため、以下の読み取り専用SQLを開発用DBで実行する。

```sql
SHOW CREATE DATABASE roadmap_db;
SHOW CREATE TABLE roadmap_db.users;
SHOW CREATE TABLE roadmap_db.tasks;
SHOW CREATE TABLE roadmap_db.sub_tasks;
SHOW INDEX FROM roadmap_db.users;
SHOW INDEX FROM roadmap_db.tasks;
SHOW INDEX FROM roadmap_db.sub_tasks;
```

確認対象はカラム型・長さ・NULL許可・DEFAULT・自動採番・外部キー削除ルール・インデックス・文字コード・照合順序とする。本書更新時点では実DDLとの照合は未実施であり、確認後に必要な差分を反映する。
