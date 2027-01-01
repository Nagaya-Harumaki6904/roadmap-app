# はるまきロードマップ | Roadmap App

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-green)
![MySQL](https://img.shields.io/badge/MySQL-8.4-blue)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-HTML-darkgreen)
![Maven](https://img.shields.io/badge/Maven-Build-red)
![JavaScript](https://img.shields.io/badge/JavaScript-ES6%2B-yellow)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)
![AWS](https://img.shields.io/badge/AWS-EC2-FF9900)
![Tests](https://img.shields.io/badge/Tests-75%2F75%20passed-brightgreen)

<img src="src/main/resources/static/images/birds/blue.png" alt="応援してくれるセキセイインコのはるまき" width="110">

個人の目標や学習計画を管理し、優先度・締切・進捗状況を可視化するWebアプリケーションです。

以前一緒に暮らしていたセキセイインコの「はるまき」をモチーフにした応援機能を取り入れ、楽しみながら目標達成を目指せる仕組みを実装しました。

## 公開URL

**[はるまきロードマップを利用する](https://roadmap.liptodon0877.com/tasks)**

- 開発開始日：2026年12月5日
- AWS公開日：2027年1月1日
- 開発状況：主要機能実装済み・自動テスト75件成功・AWS公開済み
- ログイン不要でタスクの閲覧と応援が可能
- PC・スマートフォン対応
- タスクの登録・編集・削除は管理者のみ利用可能

現在は実際の学習目標を登録し、アプリケーションを運用しています。

## 1. 主な機能

### タスク管理

- タスクの新規登録・編集・削除
- 優先度（高・中・低）の設定と色分け
- 締切日時の設定と残り時間のリアルタイム表示
- 進行中・期限切れ・完了済みタスクの分類
- 各グループ5件単位のページネーション
- 期限切れ・完了済みグループの折りたたみ表示
- 小タスクの追加・名称変更・削除・完了状態変更
- 小タスクの完了状況に応じた進捗率の自動計算
- 全小タスク完了時の親タスクの自動完了と、未完了への変更時の再開
- 小タスクがない親タスクの手動完了・再開

### 応援機能

- ログイン不要でタスクを応援
- 非同期通信による応援数の更新
- 4色（ブルー・ラベンダー・ブルーグレー・ミント）のはるまき画像をランダムに切り替え
- ハートと「+1」のエフェクトによる操作へのフィードバック
- 完了・期限切れ時の専用画像への切り替え
- 完了・期限切れタスクに対する応援操作の制限

### 認証・認可

- 管理者のログイン・ログアウト
- ログアウト時の確認ダイアログ
- Spring Securityによる管理機能へのアクセス制御
- BCryptによるパスワードのハッシュ化
- CSRF対策とサーバー側の入力値検証

### 画面・操作性

- PC・スマートフォンの画面幅に対応したレスポンシブデザイン
- タスク一覧から詳細画面への遷移
- 小タスク操作時の非同期更新
- 入力エラー・通信エラー時のメッセージ表示
- Font Awesomeによる操作アイコンの表示統一
- アニメーション軽減設定への対応

## 2. 利用者と操作権限

初期運用では管理者1名を想定しています。

### 管理者（ADMIN）

- タスク一覧・詳細の閲覧と応援
- 親タスクの登録・編集・削除
- 小タスクの追加・編集・削除
- 親タスク・小タスクの完了状態変更

### 閲覧者

- タスク一覧・詳細の閲覧
- 進行中タスクへの応援

閲覧者には未ログインの利用者と一般ユーザー（USER）を含みます。管理者専用の操作は画面上の表示制御だけでなく、サーバー側でも権限を確認します。

公開環境では学習目標や進捗を誰でも閲覧できるため、個人情報や機密情報は登録しない運用としています。

## 3. 使用技術・開発環境

### バックエンド

- Java 25
- Spring Boot 4.2.0 / Spring MVC
- Spring Data JPA / Hibernate
- Spring Security
- Jakarta Bean Validation
- Maven（Maven Wrapper）

### フロントエンド

- HTML5 / CSS3 / JavaScript
- Thymeleaf
- Fetch APIによる非同期通信
- Font Awesome（ローカル配置）
- レスポンシブデザイン

### データベース・テスト

- MySQL 8.4
- 開発用データベース：`roadmap_db`
- テスト用データベース：`roadmap_test_db`
- JUnit / Spring Boot Test / MockMvc
- Spring Security Test

### インフラ・実行環境

- Amazon EC2（t3.small、x86_64、東京リージョン）
- Amazon VPC / Internet Gateway / Security Group
- Amazon EBS（gp3、20 GiB）
- Elastic IP / Amazon Route 53
- AWS Billing and Cost Management（請求・コストの確認）
- Ubuntu Server 24.04 LTS
- Docker Engine / Docker Compose
- Caddy（リバースプロキシ・HTTPS・証明書管理）
- MySQL 8.4（Dockerコンテナ）

### 開発ツール・動作確認環境

- 開発OS：macOS（Intel Mac）
- 動作確認OS：macOS / Windows / スマートフォン実機
- IDE：IntelliJ IDEA
- エディタ：Visual Studio Code
- バージョン管理：Git / GitHub
- 動作確認ブラウザ：Google Chrome（PC）
- スマートフォン表示：Chromeデバイスモードおよび公開後の実機確認

UI改善前にWindows実機で動作確認を実施しています。改善後のWindows実機での再確認は今後の課題としています。

## 4. アーキテクチャ

### アプリケーション構成

MVC構成を基本とし、表示・リクエスト処理・業務ロジック・データアクセスの責務を分離しています。

```mermaid
flowchart TD
    Browser["ブラウザ<br/>HTML / CSS / JavaScript"]
    Security["Spring Security"]
    Controller["Controller"]
    Service["Service"]
    Repository["Repository / Spring Data JPA"]
    DB[("MySQL")]
    View["Thymeleaf / JSONレスポンス"]

    Browser --> Security
    Security --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> DB
    Controller --> View
    View --> Browser
```

- Controller：HTTPリクエストの処理・入力値検証・レスポンスの返却
- Service：タスク管理・進捗計算・状態同期・応援処理
- Repository：データベースへのアクセス
- Entity：データ構造とエンティティの状態管理
- DTO：画面表示・入力・APIレスポンスに使用するデータ
- Thymeleaf：サーバーサイドでのHTML生成
- JavaScript：カウントダウン・非同期通信・画面更新・応援演出

データベースではユーザー、親タスク、小タスクを別テーブルで管理しています。ER図とテーブル定義は[データベース設計書](docs/database-design.md)を参照してください。

### AWSインフラ構成

現在は小規模な個人用Webアプリケーションとして、運用コストと構成の簡潔さを重視した単一EC2構成を採用しています。

```mermaid
flowchart TB
    User["閲覧者・管理者"]
    DNS["Route 53<br/>DNS名前解決"]
    Manager["管理者のPC"]
    EIP["Elastic IP"]
    IGW["Internet Gateway"]

    User -. DNS照会 .-> DNS
    DNS -. IPアドレスを返却 .-> User
    User -->|HTTP 80 / HTTPS 443| EIP
    Manager -->|SSH 22 接続元制限| EIP
    EIP --> IGW

    subgraph VPC["Amazon VPC / 東京リージョン"]
        subgraph Public["パブリックサブネット / 単一AZ"]
            SG["Security Group"]
            subgraph EC2["Amazon EC2 / Ubuntu"]
                SSH["SSHサーバー"]
                Caddy["Caddy<br/>HTTPS・リバースプロキシ"]
                subgraph Compose["Docker Compose"]
                    App["Spring Boot"]
                    MySQL[("MySQL 8.4")]
                    Volume["Docker Volume"]
                    App -->|内部通信| MySQL
                    MySQL --> Volume
                end
                EBS[("EBS gp3")]
                Volume --> EBS
                Caddy -->|ローカル接続| App
            end
            SG -->|HTTP / HTTPS| Caddy
            SG -->|SSH| SSH
        end
    end
    IGW --> SG
```

- 既存ドメインを再利用し、ロードマップ専用サブドメインを作成
- VPC・サブネット・Internet Gateway・ルートテーブル・Security Groupを手動で構築
- HTTPSをCaddyで処理し、HTTPからHTTPSへリダイレクト
- Spring Bootのホスト側公開ポートはループバックに限定し、MySQLのポートはホストに公開しない
- SSH接続元を管理者のIPアドレスに制限
- データベースの認証情報にはGit管理対象外の環境変数を使用
- 開発端末でビルドしたDockerイメージを暗号化通信でEC2へ転送
- Dockerの再起動ポリシーを設定し、MySQLのデータを名前付きボリュームに永続化
- AWS上で手動バックアップを取得し、Macにも保管

現在はALB・NAT Gateway・Fargate・RDSを使用せず、必要最小限のリソースで構成しています。単一EC2のため冗長構成ではなく、障害時の自動フェイルオーバーには対応していません。

また、開発用Docker Compose設定と公開環境用設定は区別しています。公開環境用設定は、機密情報を除いた形でリポジトリに記録する予定です。

## 5. 実装・品質面の工夫

### データ整合性・同時実行

応援数の加算にはデータベース側での更新処理を使用し、同時応援による加算結果の消失を防ぐ設計としています。

同時実行テストでは、タスク情報の更新によって応援数が上書きされる不具合（BUG-006）を検出しました。TaskエンティティにHibernateの`@DynamicUpdate`を追加し、変更されたカラムのみを更新対象とすることで、今回検出した競合を修正しました。

修正後の同時実行テストと一括テストで正常動作を確認しています。すべての同時更新競合を解消する仕組みではないため、必要に応じて追加対策を検討します。

### 入力値・例外処理

- 親タスク名・小タスク名は1〜50文字、説明は最大500文字に制限
- クライアント側とサーバー側の両方で入力値を検証
- 存在しないデータや許可されていない状態変更に対して適切なHTTPステータスを返却
- 非同期処理中の連続操作を抑制し、通信失敗時には利用者に通知

### 保守性・操作性

- Controller・Service・Repository・DTOの責務を分離
- 大規模なCSSを画面・機能単位のファイルへ分割
- 共通CSS変数で配色やデザイン設定を管理
- 操作アイコンをFont Awesomeに統一し、環境による表示差異を軽減
- ページネーションを導入し、タスクが増えた場合の一覧表示を改善
- 不具合の発生事象・原因・修正内容・再テスト結果を文書化

### 開発・学習方法

実装やテスト設計には生成AI（ChatGPT）を活用し、コードの内容を確認しながら手書き実装やコードの取り込み、動作検証、修正を進めています。

エラー発生時にはスタックトレース、HTTPレスポンス、SQLログなどを確認し、原因の調査と回帰テストを行っています。Gitでは変更の目的ごとにコミットし、ブランチを利用して機能改善を進めました。

AWSでは以前のFargate環境に残っていた未使用リソースの課金を確認・整理したうえで、費用管理と新規インフラの設計・構築を実施しました。

## 6. テスト実績

最終一括テスト実施日：2027年1月1日

- 既存の自動テスト：64件成功
- ページネーション関連の追加テスト：11件成功
- 合計：75件成功、失敗・エラー・スキップなし

```text
Tests run: 75, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

主な検証内容は以下のとおりです。

- Service層・Controller層の正常系および異常系
- 入力値の境界値検証
- 認証・認可・CSRF対策
- 同時実行・データ整合性
- ページネーションの件数境界・不正なページ指定
- CSSリファクタリング後の回帰確認
- 応援画像の表示不具合（BUG-004）修正後の手動回帰テスト10件
- Docker環境での基本動作とコンテナ再作成後のデータ永続化
- AWS公開環境での基本動作テスト10件
- スマートフォン実機での画面表示・操作確認

上記バッジと結果は記録済みのテスト実績です。CIによるリアルタイムの実行結果や、コードカバレッジ100%を示すものではありません。

## 7. ローカル環境での実行

リポジトリを取得し、プロジェクトのルートディレクトリで操作してください。Dockerを利用する方法と、JDK・MySQLを直接利用する方法があります。

### 方法A：Docker Composeを利用する

前提環境：Docker Engine（またはDocker Desktop）、Docker Compose、Git。

初回起動前に`.env.example`を参考に`.env`を作成し、以下の変数へ、それぞれ異なる安全なパスワードを設定してください。

- `MYSQL_ROOT_PASSWORD`
- `MYSQL_PASSWORD`

`.env`はGit管理対象外です。すでにデータベースを初期化している環境では、既存のパスワードをむやみに変更しないでください。

設定を確認し、コンテナを起動します。

```bash
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

起動後のURL：

- タスク一覧：<http://localhost:8081/tasks>
- ログイン：<http://localhost:8081/login>

停止時は以下のコマンドを実行します。

```bash
docker compose down
```

名前付きボリュームにデータを保持します。`docker compose down -v`はデータベースのボリュームも削除するため、初期化を意図しない限り使用しないでください。

### 方法B：JDKとMySQLを直接利用する

前提環境：JDK 25、MySQL 8.4、Git、Maven Wrapper（プロジェクト同梱）。

MySQLを起動し、開発用・テスト用のデータベースを別々に準備します。

```sql
CREATE DATABASE IF NOT EXISTS roadmap_db
    CHARACTER SET utf8mb4;

CREATE DATABASE IF NOT EXISTS roadmap_test_db
    CHARACTER SET utf8mb4;
```

接続先・ユーザー名・パスワードは各自の環境に合わせて設定してください。

- 開発用設定：`src/main/resources/application.properties`
- テスト用設定：`src/test/resources/application-test.properties`（testプロファイル）

macOS / Linux：

```bash
./mvnw spring-boot:run
```

Windows PowerShell：

```powershell
.\mvnw.cmd spring-boot:run
```

起動後のURL：

- タスク一覧：<http://localhost:8080/tasks>
- ログイン：<http://localhost:8080/login>

### 管理者アカウント

閲覧と応援にはログイン不要です。管理機能を使用するには、BCryptでハッシュ化したパスワードを持つ有効なADMINアカウントを各環境のデータベースに登録する必要があります。

初回管理者作成を含む、配布用の詳しいセットアップ手順は今後整備します。本番用の認証情報や秘密鍵、データベースバックアップをGitHubに登録しないでください。

### 自動テストの実行

MySQLを起動し、テスト用データベースへの接続設定を確認してから実行してください。

macOS / Linux：

```bash
./mvnw clean test
```

Windows PowerShell：

```powershell
.\mvnw.cmd clean test
```

テストによってテーブルやデータが作成・更新・削除される場合があるため、開発用・公開用ではなく、テスト専用データベースを使用してください。

## 8. 設計・テストドキュメント

- [要件定義書](docs/requirements.md)：アプリの目的・機能・非機能要件
- [画面設計書](docs/screen-design.md)：画面構成・画面遷移・表示仕様
- [データベース設計書](docs/database-design.md)：ER図・テーブル定義・制約
- [テスト仕様書](docs/test-specification.md)：テスト項目・期待結果・実施結果
- [不具合管理表](docs/bug-report.md)：不具合の原因・修正・再テスト
- [改善計画書](docs/improvement-plan.md)：リファクタリング・今後の改善

AWSインフラ設計書およびデプロイ手順書は整備予定です。

## 9. 開発状況・今後の予定

### 完了

- [x] 要件定義・画面設計・データベース設計
- [x] タスク・小タスク管理機能
- [x] 締切・進捗・応援機能
- [x] 管理者認証・認可
- [x] 手動テスト・自動テスト（自動75件成功）
- [x] CSSのファイル分割・応援画像の表示不具合修正
- [x] 操作アイコンの改善・ページネーション
- [x] Dockerを利用した実行環境の構築
- [x] AWSへのデプロイ・HTTPS対応
- [x] 公開環境の基本動作確認・スマートフォン実機確認
- [x] データベースの手動バックアップ・サーバー外への保管

### 今後の予定

- [ ] AWSインフラ設計書・デプロイ手順書の整備
- [ ] 公開環境用Compose設定の文書化・管理
- [ ] DBバックアップの定期実行・別環境での復元テスト
- [ ] UI改善後のWindows実機・低解像度画面の再確認
- [ ] 運用監視・セキュリティ対策・費用管理の継続的な改善
- [ ] 応援機能の不正利用対策
- [ ] ローカル配布用のセットアップ手順の整備
- [ ] 本番DBのスキーマ変更管理の導入
- [ ] 必要に応じたAmazon RDS for MySQLへの移行・構成の拡張

## 10. 利用・ライセンスについて

個人利用や学習用途で使いやすいアプリケーションを目指しています。配布方法、利用条件、ライセンスの詳細は今後整備予定です。

---

はるまきと一緒に、ひとつずつ目標を達成していきましょう。
