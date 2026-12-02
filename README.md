# Muse Auto Approve for Android

Muse ([muse.ai](https://muse.ai/)) の非公式 Android クライアントです。Muse が表示する承認カードのうち、**あなたが明示的に許可した低リスクの操作だけ**を自動で承認します。

デスクトップ向け Chrome 拡張 [muse-auto-approve](https://github.com/tonbiattack/muse-auto-approve) の Android 版で、同じ判定規則を Kotlin に移植しています。

> **非公式アプリです。** Muse およびその運営とは関係ありません。Muse の利用規約に従って自己責任で使用してください。自動承認は Muse 側の UI に依存するため、仕様変更で動かなくなることがあります。

## できること

- Muse をアプリ内の WebView で開き、ログインしてそのまま操作する（セッションは WebView の Cookie に保持）
- 承認カードの内容を読み取り、信頼したサイト・チャット・操作だけを自動で承認する
- 自動承認の ON/OFF、モード（信頼したものだけ / すべて許可）、緊急停止
- 承認履歴の表示（端末内に最大 200 件）、手動承認待ちの一覧と通知
- 日本語 / 英語 UI

## できないこと（設計上の制限）

- **購入・決済は自動承認しません。** 信頼設定に関係なく手動です（アプリから「今回だけ許可」を押したときだけ承認します）。
- **削除・上書きなどの破壊的な操作も自動承認しません。** 自分で内容を確認して押してください。
- 未知の承認カードは常に手動です。
- ダウンロード、ポップアップウィンドウ、Muse 以外のサイトはアプリ内で扱いません（外部ブラウザへ渡すか、ブロックします）。
- Muse の画面を完全に置き換えるものではなく、WebView で表示しているだけです。

## インストール

署名済み APK は [Releases](https://github.com/tonbiattack/muse-auto-approve-android/releases) にあります。
更新を追従するなら [Obtainium](https://github.com/ImranR98/Obtainium) が便利です。

### Obtainium で入れる

1. Obtainium の「アプリを追加」で次の URL を貼ります。
   `https://github.com/tonbiattack/muse-auto-approve-android`
2. リポジトリの種類は自動判定（GitHub Releases）のままで構いません。
3. 最新リリースの `muse-auto-approve-vX.Y.Z.apk` がインストールされます。

`obtainium://add/https://github.com/tonbiattack/muse-auto-approve-android` のディープリンクでも登録できます。

### 手元でビルドする

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

必要なもの: JDK 21、Android SDK（compileSdk 36、build-tools 36.1.0）。

署名済みの release APK をローカルで作る場合は、次の環境変数を設定して `:app:assembleRelease` を実行します。

| 変数 | 内容 |
| --- | --- |
| `RELEASE_KEYSTORE_FILE` | キーストアのパス |
| `RELEASE_KEYSTORE_PASSWORD` | キーストアのパスワード |
| `RELEASE_KEY_ALIAS` | 鍵のエイリアス |
| `RELEASE_KEY_PASSWORD` | 鍵のパスワード |

`v*` タグを push すると `.github/workflows/release.yml` が署名済み APK を作成し、GitHub Release に添付します。


## 使い方

1. アプリを開くと Muse のログイン画面が表示されます。ログインしてください。
2. 右上のステータスが「手動」の状態では、承認は一切自動化されません。
3. 設定 →「自動承認を有効にする」をオンにします。リスクの説明に同意する必要があります。
4. 承認の範囲を選びます。
   - **信頼したものだけ**（既定）: 設定で信頼したサイト・チャット・操作だけを承認します。
   - **すべて許可**: Muse が求めるサイト移動と操作をすべて承認します。購入と破壊的な操作は手動のままです。
5. 承認カードが出たら、まずは手動で内容を確認してください。信頼してよい相手なら、下部の承認待ち一覧から
   「このサイトを信頼」「この操作を信頼」「チャットを信頼」を選びます。次回から同じ相手は自動で承認されます。
6. 何かおかしいと感じたら、画面上部のステータスを押すか設定の「緊急停止」で、すべての自動承認を即座に止められます。

### 承認のルール

| カードの種類 | 自動承認の条件 |
| --- | --- |
| サイト移動 | 信頼したサイト（サブドメイン指定可）に一致、または「すべて許可」 |
| アップロード | 宛先サイトを指定した信頼済みの操作ルール、または「すべて許可」＋アップロードを含める |
| ツール操作 | 信頼済みの操作ルール（ツール名またはポリシー、サイト指定可）、または「すべて許可」＋操作を含める |
| 購入・決済 | 自動承認しない（「今回だけ許可」のみ） |
| 破壊的な操作 | 自動承認しない |
| 不明なカード | 自動承認しない |

同一の承認は 5 秒以内に再クリックせず、1 回の走査で押すのは最大 1 枚、最短間隔 700ms、1 分あたり 12 枚までに制限しています。同じ承認に対するクリックは 3 回までで、反応がなければ手動に切り替わります。

## Chrome 拡張との違い

| 項目 | Chrome 拡張 | 本アプリ |
| --- | --- | --- |
| 実行環境 | デスクトップ Chrome | Android WebView |
| 判定ロジック | content script（JavaScript） | Kotlin（`ApprovalPolicy` / `ApprovalEngine`） |
| 実行するスクリプト | content / shared / bridge の 3 本 | メイン world に 1 本（DOM 走査とクリックのみ） |
| 通知 | ツールバーのバッジ | 手動承認待ちの通知 |
| バックグラウンド | タブが生きている間は動作 | OS の制限で停止することがある |
| タブ | 複数タブ | 単一の WebView |
| 購入・破壊的操作 | 設定次第で自動化 | 常に手動 |

## 既知の制約

- **検証はエミュレータでの限定的なものです。** Android 16（API 36）のエミュレータで、起動、muse.ai の表示、承認カードの検出から手動承認・自動承認・信頼設定・履歴・日本語 UI までを確認しました。ただし承認カードは Muse の DOM を模した試験用のカードで、**実際の Muse の承認フローや実機での検証は未実施**です。Muse の画面構造や承認カードの DOM が変わると、自動承認は動かなくなる可能性があります（その場合も手動承認は可能です）。
- **バックグラウンドや画面消灯中は WebView が停止することがあります。** Android はバックグラウンドの WebView のタイマーやネットワークを止めます。アプリを前面に戻すと再開しますが、バックグラウンドでの継続動作は保証しません。通知は「手動承認待ちがある」ことだけを知らせます。
- **タスク完了の通知はありません。** Muse 側に安定した完了イベントが無いため実装していません。
- ダウンロード、ポップアップ、`target="_blank"` のリンクはアプリ内で開けません。
- WebView の Cookie を消すと再ログインが必要です。アプリをアンインストールすると設定と履歴も消えます。
- Muse の UI は変更される可能性があります。カードのセレクタ（`data-testid="hatch-inline-approval-card"` など）に依存しています。

## プライバシー

- 承認の判定はすべて端末内で行います。外部のサーバーや有料 API には送信しません。
- 履歴と設定はアプリのローカル storage（SharedPreferences）にだけ保存します。
- WebView は `muse.ai` とそのサブドメイン（HTTPS のみ）だけをアプリ内で開きます。それ以外は外部ブラウザに渡します。

## 開発

```
app/src/main/
├── assets/muse_approval.js      # DOM 走査・カードのクリック（メイン world）
├── java/com/tonbiattack/museautoapprove/
│   ├── core/Hosts.kt            # ホスト名の正規化・照合
│   ├── data/                    # 設定・履歴のモデルと保存
│   ├── engine/                  # カード解析・承認ポリシー・暴走防止
│   ├── web/                     # WebView、ブリッジ、URL ポリシー
│   ├── notify/                  # 手動承認待ちの通知
│   └── ui/                      # Compose の画面
└── res/                         # 文字列（en / ja）、テーマ、アイコン
```

```bash
./gradlew :app:testDebugUnitTest   # 判定ロジックの単体テスト
./gradlew :app:assembleDebug       # APK
```

判定ロジック（`engine/`、`core/Hosts.kt`、`web/MuseUrlPolicy.kt`）は Android に依存しないので、JVM の単体テストで検証しています。DOM 走査は `assets/muse_approval.js` に閉じ込め、危険な判断はすべて Kotlin 側で行います。

不具合や Muse の UI 変更への追従は [Issues](https://github.com/tonbiattack/muse-auto-approve-android/issues) へ。

## ライセンス

[MIT License](LICENSE)
