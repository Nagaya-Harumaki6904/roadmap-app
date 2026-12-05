# データベース設計書

## 1. 概要

本アプリケーションでは、MySQLをデータベースとして使用する。

ローカル環境ではMySQLを使用し、将来的にはAWS RDS for MySQLへの移行を想定する。

### 1.1 使用テーブル

| テーブル名 | 内容 |
|---|---|
| users | ログインユーザー情報・権限 |
| tasks | 親タスク情報 |
| sub_tasks | 小タスク情報 |

### 1.2 設計方針

- ユーザーごとにタスクを管理できる構成とする。
- 初期段階では管理者1名で運用する。
- ログインしていないユーザーは閲覧のみ可能とする。
- 管理者はタスクの登録・編集・削除を行える。
- 応援数は親タスクごとに管理する。
- 進捗率は小タスクの完了状況から計算する。
- 期限切れ状態は期限と完了状態から判定する。
- 画像ファイルはデータベースに保存しない。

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
        VARCHAR role
        BOOLEAN enabled
        DATETIME created_at
        DATETIME updated_at
    }

    tasks {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR task_name
        VARCHAR priority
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

## 3. テーブル定義

### 3.1 users（ユーザー）

ログインユーザーの情報と権限を管理する。

| カラム名 | データ型 | NULL | キー | 説明 |
|---|---|---|---|---|
| id | BIGINT | NOT NULL | PK | ユーザーID |
| username | VARCHAR(50) | NOT NULL | UNIQUE | ログインユーザー名 |
| email | VARCHAR(255) | NULL | UNIQUE | メールアドレス |
| password_hash | VARCHAR(255) | NOT NULL | | ハッシュ化したパスワード |
| role | VARCHAR(20) | NOT NULL | | 権限 |
| enabled | BOOLEAN | NOT NULL | | アカウント有効状態 |
| created_at | DATETIME | NOT NULL | | 登録日時 |
| updated_at | DATETIME | NOT NULL | | 更新日時 |

**権限（role）**

| 値 | 内容 |
|---|---|
| ADMIN | 管理者 |
| USER | 一般ユーザー |

- 初期状態では管理者アカウントを1件登録する。
- usernameをログイン時の識別子として使用する。
- emailは将来の機能拡張を考慮して用意する。
- password_hashには平文パスワードを保存しない。
- パスワードのハッシュ化にはBCryptを使用する。
- enabledがfalseの場合はログインを許可しない。

### 3.2 tasks（親タスク）

ロードマップに登録するタスクの情報を管理する。

| カラム名 | データ型 | NULL | キー | 説明 |
|---|---|---|---|---|
| id | BIGINT | NOT NULL | PK | タスクID |
| user_id | BIGINT | NOT NULL | FK | 所有ユーザーID |
| task_name | VARCHAR(200) | NOT NULL | | タスク名 |
| priority | VARCHAR(1) | NOT NULL | | 優先度 |
| deadline | DATETIME | NOT NULL | | 締切日時 |
| description | TEXT | NULL | | タスク説明 |
| completed | BOOLEAN | NOT NULL | | 完了状態 |
| completed_at | DATETIME | NULL | | 完了日時 |
| cheer_count | INT UNSIGNED | NOT NULL | | 応援数 |
| created_at | DATETIME | NOT NULL | | 登録日時 |
| updated_at | DATETIME | NOT NULL | | 更新日時 |

**優先度（priority）**

| 値 | 内容 |
|---|---|
| H | 高 |
| M | 中 |
| L | 低 |

**初期値**

- completed：false
- cheer_count：0

**設計方針**

- user_idによってタスクの所有者を識別する。
- 優先度はH・M・Lの3種類とする。
- deadlineには日付と時刻の両方を保存する。
- 入力時に時刻が指定されていない場合は23:59として保存する。
- completedで親タスクの完了状態を管理する。
- 完了時にはcompleted_atに完了日時を記録する。
- 未完了に戻した場合はcompleted_atをNULLにする。
- cheer_countで応援数を管理する。

### 3.3 sub_tasks（小タスク）

親タスクに紐づく小タスクを管理する。

| カラム名 | データ型 | NULL | キー | 説明 |
|---|---|---|---|---|
| id | BIGINT | NOT NULL | PK | 小タスクID |
| task_id | BIGINT | NOT NULL | FK | 親タスクID |
| task_name | VARCHAR(200) | NOT NULL | | 小タスク名 |
| completed | BOOLEAN | NOT NULL | | 完了状態 |
| sort_order | INT | NOT NULL | | 表示順 |
| created_at | DATETIME | NOT NULL | | 登録日時 |
| updated_at | DATETIME | NOT NULL | | 更新日時 |

**初期値**

- completed：false
- sort_order：登録順に設定する。

**設計方針**

- task_idによって親タスクと関連付ける。
- 1つの親タスクに複数の小タスクを登録できる。
- 小タスクの追加・削除・名称変更・完了状態変更に対応する。
- sort_orderによって画面上の表示順を管理する。

## 4. テーブル間の関連

### 4.1 users と tasks

1人のユーザーが複数の親タスクを所有できる。

- users.id：主キー
- tasks.user_id：外部キー

初期段階では管理者1名がすべてのタスクを管理する。

### 4.2 tasks と sub_tasks

1つの親タスクに複数の小タスクを登録できる。

- tasks.id：主キー
- sub_tasks.task_id：外部キー

親タスクを削除した場合、紐づく小タスクも削除する。

## 5. 制約・インデックス

### 5.1 主キー

各テーブルのidを主キーとする。

### 5.2 外部キー

| テーブル | カラム | 参照先 | 削除時の動作 |
|---|---|---|---|
| tasks | user_id | users.id | RESTRICT |
| sub_tasks | task_id | tasks.id | CASCADE |

- ユーザーの削除によってタスクが意図せず消えることを防ぐ。
- 親タスクの削除時には小タスクも削除する。

### 5.3 UNIQUE制約

| テーブル | カラム | 内容 |
|---|---|---|
| users | username | ユーザー名の重複を禁止 |
| users | email | メールアドレスの重複を禁止 |

### 5.4 その他の制約

- tasks.priorityはH・M・Lのみ許可する。
- tasks.cheer_countは0以上とする。
- users.roleはADMINまたはUSERとする。

### 5.5 インデックス

| テーブル | インデックス | 目的 |
|---|---|---|
| users | username（UNIQUE） | ログイン時の検索 |
| tasks | user_id, completed, priority, deadline | タスク一覧の検索・並び替え |
| sub_tasks | task_id, sort_order | 小タスクの取得・並び替え |

## 6. データ管理・計算ルール

### 6.1 タスクの表示区分

期限切れ状態を独立したカラムとして保存せず、以下の条件で判定する。

| 区分 | 判定条件 |
|---|---|
| 通常タスク | 未完了かつ期限前 |
| 期限切れタスク | 未完了かつ期限経過 |
| 完了済みタスク | completed = true |

期限切れ判定には現在日時とdeadlineを使用する。

### 6.2 進捗率

進捗率はデータベースに保存せず、小タスクの完了状況から計算する。

計算式：

進捗率 ＝ 完了した小タスク数 ÷ 小タスク総数 × 100

- 小タスクが0件の場合は「未設定」と表示する。
- 進捗表示は5段階に換算する。
- 小タスクがすべて完了した場合、親タスクも完了状態にする。

### 6.3 親タスクの完了状態

- 小タスクがすべて完了した場合、親タスクを自動的に完了状態にする。
- 小タスクが0件の場合は、管理者が親タスクを直接完了できる。
- 完了状態を解除した場合、completed_atをNULLにする。
- 小タスクの操作に伴う親タスクの状態変更は、アプリケーション側で制御する。

### 6.4 応援数

- cheer_countに応援数を保存する。
- 応援ボタンを押すと応援数を1増やす。
- 応援数は親タスクごとに管理する。
- 期限切れ・完了済みタスクでは応援ボタンを無効にする。
- 初期段階では応援者の個人識別や重複制御は行わない。

## 7. 画像ファイル管理

インコの画像はデータベースに保存せず、Spring Bootの静的ファイルとして管理する。

### 7.1 保存場所

```text
src/main/resources/static/images/birds/
```

### 7.2 画像管理方針

| 項目 | 管理方法 |
|---|---|
| 画像ファイル | ローカルファイル |
| 画像の識別 | Javaのenum |
| 画像の呼び出し | キーワード |
| 画像の保存先 | static/images/birds/ |

画像の種類はJavaのenumで管理する。

例：

- CHEER_BLUE
- CHEER_LAVENDER
- CHEER_GRAY
- CHEER_MINT
- HAPPY
- SAD

応援ボタンの色変更や、完了・期限切れ時の表情変更に使用する。

将来的にAWSへ移行する際は、S3とCloudFrontから画像を配信する構成を想定する。

## 8. 文字コード・日時管理

| 項目 | 設定 |
|---|---|
| データベース | MySQL |
| 文字コード | utf8mb4 |
| 照合順序 | utf8mb4_0900_ai_ci |
| 日時型 | DATETIME |
| アプリケーション日時 | Asia/Tokyo |

日時の登録・更新はアプリケーション側で管理する。

## 9. 将来的な拡張

初期段階では以下の機能は実装しないが、必要に応じて拡張できる構成とする。

- ユーザーごとのタスク管理
- 応援履歴を管理するcheer_logsテーブル
- 応援者の識別・重複制御
- メールアドレスを利用したパスワード再設定
- ユーザーごとの画像・表示設定

## 10. データベース構築方針

- 開発環境：ローカルMySQL 8.4
- 将来の本番環境：AWS RDS for MySQL
- ORM：Spring Data JPA
- テーブル作成・更新：開発中はHibernateのDDL自動更新を利用する。
- 本番環境ではDBスキーマの変更を管理する仕組みを導入し、自動更新に依存しない運用を検討する。

