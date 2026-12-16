<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="HyperLPA アイコン" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <strong>日本語</strong> ·
  <a href="ko.md">한국어</a> ·
  <a href="de.md">Deutsch</a> ·
  <a href="es.md">Español</a> ·
  <a href="fr.md">Français</a> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  対応する eUICC リーダー経由で eSIM プロファイルを管理できる、ネイティブ Android 向け Local Profile Assistant です。
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Android チェック"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="GPL-3.0 ライセンス"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="GitHub リリース"></a>
</p>

Miuix インターフェース上で eSIM プロファイルの管理、新規ダウンロード、切り替えを行えます。
対応スマートフォン本体、USB・Bluetooth リーダー、またはペアリング済みの Android 端末から eUICC に接続できます。

---

## スクリーンショット

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">プロファイル</th>
      <th width="33%" align="center">詳細</th>
      <th width="33%" align="center">プロファイルをダウンロード</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ja/profiles.webp"><img src="../screenshots/ja/profiles.webp" alt="プロファイル"></a></td>
      <td align="center"><a href="../screenshots/ja/profile-details.webp"><img src="../screenshots/ja/profile-details.webp" alt="プロファイル詳細"></a></td>
      <td align="center"><a href="../screenshots/ja/download.webp"><img src="../screenshots/ja/download.webp" alt="ダウンロード確認"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">外観と表示</th>
      <th width="33%" align="center">設定</th>
      <th width="33%" align="center">ダークモード</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ja/appearance.webp"><img src="../screenshots/ja/appearance.webp" alt="外観エディター"></a></td>
      <td align="center"><a href="../screenshots/ja/settings.webp"><img src="../screenshots/ja/settings.webp" alt="設定"></a></td>
      <td align="center"><a href="../screenshots/ja/profiles-dark.webp"><img src="../screenshots/ja/profiles-dark.webp" alt="ダークモードのプロファイル"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">通知</th>
      <th width="33%" align="center">ツール</th>
      <th width="33%" align="center">初期設定</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ja/notifications.webp"><img src="../screenshots/ja/notifications.webp" alt="通知"></a></td>
      <td align="center"><a href="../screenshots/ja/tools.webp"><img src="../screenshots/ja/tools.webp" alt="ツール"></a></td>
      <td align="center"><a href="../screenshots/ja/onboarding.webp"><img src="../screenshots/ja/onboarding.webp" alt="初期設定"></a></td>
    </tr>
  </tbody>
</table>

</div>

スクリーンショットは Miuix OS4 Glass とフローティングナビゲーションバーを採用した HyperLPA v0.1.8 のものです。表示されているプロファイル、識別子、メッセージはすべて架空のものであり、通信事業者名はイメージです。

---

## はじめに

Android 13 以降、対応 eUICC、および対応リーダーが必要です。

1. 多くの最新スマートフォン・タブレットでは、[GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) から **`app-arm64-v8a-release.apk`** をダウンロードします。
2. **設定 → eUICC リーダー** を開き、使用するリーダー方式を有効にしてリーダーを検出します。
3. リーダーを選択し、通信事業者のアクティベーションコードまたは QR コードからプロファイルをダウンロードします。

> [!IMPORTANT]
> eSIM 搭載端末であっても、すべての端末でアプリから eUICC へアクセスできるとは限りません。利用可否はハードウェア、ファームウェア、Android 権限、およびカードの APK 署名許可リストに依存します。
> 標準 APK は公開されている [9eSIM コミュニティキー](https://github.com/9esim/9eSIMCommunityKey) で署名されています。

対応リーダーバックエンドは Android OMAPI、NBridge / OTBridge、USB CCID、Bluetooth LE、RemoCard v2 です。システム権限が必要な特権テレフォニー版はソースビルドで提供しています。Bluetooth リーダーを使用する場合は、先に Android の設定でペアリングし、「付近のデバイス」権限を許可してください。

旧型 ARM 端末や x86 エミュレーター向けの APK も公開しています。端末の ABI に一致するファイルを選び、リリースの `SHA256SUMS` で検証してください。

HyperLPA の **設定 → 言語** からアプリ言語を選択、またはシステム言語に追従できます。Web ダッシュボードでも **言語** メニューから選択可能です。
英語、スペイン語、簡体字中国語、繁体字中国語、フランス語、ドイツ語、日本語、韓国語、ブラジルポルトガル語に対応しています。未翻訳の項目は英語で表示されます。

## 主な機能

- プロファイルの有効化・無効化・名前変更・削除に加え、タグ、リマインダー、通信事業者アイコンで整理。
- アクティベーションコード、QR コード、`lpa:` リンクからのダウンロード、一括ダウンロードキュー、フォアグラウンド進捗表示に対応。
- eUICC の空き容量、互換性チェック結果、プロファイル詳細の確認、保留通知の処理、操作履歴の閲覧。
- 暗号化リレーを介してペアリング済み Android 端末のリーダー管理や通知共有に対応。
- ライブズームアウト式の外観エディターで、ライト・ダーク・システム連動テーマ、ダイナミックカラー、エフェクト、カード表示をプレビューしながら調整。
- パスワード暗号化による設定・メタデータのバックアップ、設定内インライン検索、秘匿化済みサポートレポートのエクスポートに対応。インストール済み eSIM プロファイルはカード上に保持されます。

## リモートアクセス

[暗号化リレー](../relay/README.md)で Android 端末をペアリングすると、リモート側のリーダー管理や共有通知の閲覧が可能です。[Web ダッシュボード](../web/README.md)も利用できます。通知共有には Android の通知アクセス権限と、各閲覧端末ごとの明示的な許可が必要です。

## プライバシー

HyperLPA は設定とプロファイルメタデータを端末内に保存します。オプションの事業者アイコン取得とプロファイル容量予測には外部サービスを使用するため、アイコン取得時に IP アドレスと事業者名が送信される場合があります。インストールレポートの自動アップロードは行いません。

## ソースからのビルド

Java 21、Android SDK 37、NDK `29.0.14206865` が必要です。

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

デバッグ APK は `app/build/outputs/apk/debug/` に出力されます。

## クレジット

LPA エンジンには [OpenEUICC](https://github.com/estkme-group/openeuicc) と [lpac](https://github.com/estkme-group/lpac) を使用しています。
リーダー対応、事業者アイコン検索、プロファイル容量予測（オプションの参照データベースを含む）は [NekokoLPA2](https://github.com/iebb/NekokoLPA2) を参考にしています。通信事業者アイコンは [operator-icons](https://operator-icons.pages.dev/) を使用しています。
UI には [Miuix](https://github.com/compose-miuix-ui/miuix) を採用し、アプリ情報画面や UI の一部は [Mishka](https://github.com/YuKongA/Mishka) を参考にしています。
初回起動オンボーディングの操作部と演出には [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule)、[NexioUI](https://github.com/HaoZai000/NexioUI)、[SoftGlass](https://github.com/HaoZai000/SoftGlass) を使用しています。

## コントリビューション

バグ報告や改善提案は [Issue トラッカー](https://github.com/FreeTeaspoon/HyperLPA/issues) へお寄せください。リーダー方式、Android バージョン、端末モデル、必要に応じて秘匿化済みサポートレポートを添えてください。アクティベーションコード、eUICC 識別子、認証情報は絶対に公開しないでください。

リリース準備時は、タグ名の Markdown ファイルを [`.github/release-notes/`](../.github/release-notes/) に追加し、新機能や修正点を記載します。GitHub がその内容をリリースノートとして公開します。

HyperLPA は Kotlin、Jetpack Compose、Miuix、`lpac-jni` で構築されています。
ライセンスは [GPL-3.0](../LICENSE) です。サードパーティの著作権表記は [NOTICE](../NOTICE) を参照してください。
