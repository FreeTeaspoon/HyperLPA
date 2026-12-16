<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="HyperLPA 圖示" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <strong>繁體中文</strong> ·
  <a href="ja.md">日本語</a> ·
  <a href="ko.md">한국어</a> ·
  <a href="de.md">Deutsch</a> ·
  <a href="es.md">Español</a> ·
  <a href="fr.md">Français</a> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  HyperLPA 是一款原生 Android 本地設定檔助手（LPA），可透過相容的 eUICC 讀卡機管理 eSIM 設定檔。
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Android 檢查"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="GPL-3.0 授權條款"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="GitHub 發行版本"></a>
</p>

在 Miuix 介面中管理 eSIM 設定檔、下載新方案，並在不同方案之間切換。
可透過相容手機、USB 或藍牙讀卡機，或已配對的 Android 裝置連線至 eUICC。

---

## 應用程式截圖

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">eSIM</th>
      <th width="33%" align="center">詳細資料</th>
      <th width="33%" align="center">下載 eSIM 設定檔</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/zh-Hant/profiles.webp"><img src="../screenshots/zh-Hant/profiles.webp" alt="eSIM 設定檔"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/profile-details.webp"><img src="../screenshots/zh-Hant/profile-details.webp" alt="設定檔詳細資料"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/download.webp"><img src="../screenshots/zh-Hant/download.webp" alt="確認下載"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">外觀與顯示</th>
      <th width="33%" align="center">設定</th>
      <th width="33%" align="center">深色模式</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/zh-Hant/appearance.webp"><img src="../screenshots/zh-Hant/appearance.webp" alt="外觀編輯器"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/settings.webp"><img src="../screenshots/zh-Hant/settings.webp" alt="設定"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/profiles-dark.webp"><img src="../screenshots/zh-Hant/profiles-dark.webp" alt="深色模式下的設定檔"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">通知</th>
      <th width="33%" align="center">工具</th>
      <th width="33%" align="center">初次引導</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/zh-Hant/notifications.webp"><img src="../screenshots/zh-Hant/notifications.webp" alt="通知"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/tools.webp"><img src="../screenshots/zh-Hant/tools.webp" alt="工具"></a></td>
      <td align="center"><a href="../screenshots/zh-Hant/onboarding.webp"><img src="../screenshots/zh-Hant/onboarding.webp" alt="初次引導"></a></td>
    </tr>
  </tbody>
</table>

</div>

截圖展示 HyperLPA v0.1.8 的 Miuix OS4 Glass 介面與懸浮導覽列。截圖中的設定檔、識別碼與訊息皆為虛構，電信業者名稱僅作示範之用，不代表任何合作關係。

---

## 快速開始

需要 Android 13 或更新版本、相容的 eUICC，以及受支援的讀卡機。

1. 多數新款手機與平板電腦請從 [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) 下載 **`app-arm64-v8a-release.apk`**。
2. 開啟 **設定 → eUICC 讀卡機**，啟用對應的讀卡介面並搜尋讀卡機。
3. 選擇讀卡機後，使用電信業者提供的啟用碼或 QR Code 下載設定檔。

> [!IMPORTANT]
> 手機內建 eSIM 不代表 HyperLPA 就能存取。實際是否可用取決於硬體、韌體、Android 權限與卡片的 APK 簽章白名單。
> 標準版本採用公開的 [9eSIM 社群金鑰](https://github.com/9esim/9eSIMCommunityKey)。

支援的讀卡方式包括 Android OMAPI、NBridge / OTBridge、USB CCID、低功耗藍牙（BLE）與 RemoCard v2。具備必要系統權限的系統整合環境可由原始碼建置特權版本。使用藍牙讀卡機時，請先於 Android 設定完成配對並授予「鄰近裝置」權限。

發行頁面亦提供適用於舊款 ARM 裝置與 x86 模擬器的 APK。請選擇符合裝置 ABI 的檔案，並使用該版本的 `SHA256SUMS` 驗證下載完整性。

在 HyperLPA 中前往 **設定 → 語言** 即可選擇介面語言或跟隨 Android 系統語言；網頁控制台則可在 **語言** 選單切換或跟隨瀏覽器語言。
兩者皆支援英語、西班牙語、簡體中文、繁體中文、法語、德語、日語、韓語與巴西葡萄牙語。尚未翻譯的字串會顯示為英語。

## 功能

- 啟用、停用、重新命名或刪除設定檔，並透過標籤、提醒與電信業者圖示分類管理。
- 支援透過啟用碼、QR Code 或 `lpa:` 連結下載設定檔，並提供批次佇列與前景進度顯示。
- 檢視 eUICC 儲存空間、相容性檢查結果與設定檔詳細資料，處理待傳送通知並查詢操作紀錄。
- 透過加密中繼管理已配對 Android 裝置上的讀卡機，並檢視共享的手機通知。
- 在即時縮放外觀編輯器中自訂淺色、深色或跟隨系統主題、動態配色、視覺效果與卡片版面。
- 使用密碼加密備份設定與設定檔中繼資料，支援設定內搜尋與匯出已遮罩的支援報告。已安裝的 eSIM 設定檔仍保留於卡片上。

## 遠端存取

透過[加密中繼](../relay/README.md)配對 Android 裝置後，即可管理其讀卡機並檢視共享的手機通知，亦可搭配[網頁控制台](../web/README.md)操作。通知共享需要 Android 通知存取權限，且須為每個配對檢視端個別授權。

## 隱私權

HyperLPA 會將設定與設定檔中繼資料儲存在本機。選用的電信業者圖示與設定檔大小參考資料由第三方服務提供，查詢圖示時可能揭露你的 IP 位址與電信業者。HyperLPA 不會上傳安裝報告。

## 從原始碼建置

需要 Java 21、Android SDK 37 與 NDK `29.0.14206865`。

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

建置完成的除錯版 APK 會輸出至 `app/build/outputs/apk/debug/`。

## 致謝

[OpenEUICC](https://github.com/estkme-group/openeuicc) 與 [lpac](https://github.com/estkme-group/lpac) 提供 LPA 引擎。
讀卡機支援、電信業者圖示查詢與設定檔大小預測參考了 [NekokoLPA2](https://github.com/iebb/NekokoLPA2)，選用的設定檔大小參考資料庫亦來自該專案。電信業者圖示來自 [operator-icons](https://operator-icons.pages.dev/)。
介面採用 [Miuix](https://github.com/compose-miuix-ui/miuix)，「關於」頁面與介面設計參考了 [Mishka](https://github.com/YuKongA/Mishka)。
初次啟動引導控制項與歡迎視覺效果使用 [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule)、[NexioUI](https://github.com/HaoZai000/NexioUI) 與 [SoftGlass](https://github.com/HaoZai000/SoftGlass)。

## 參與貢獻

歡迎在 [GitHub 問題追蹤器](https://github.com/FreeTeaspoon/HyperLPA/issues) 回報錯誤或提出建議。請一併附上讀卡介面、Android 版本、裝置型號，以及適當的遮罩支援報告。切勿公開啟用碼、eUICC 識別碼或憑證。

準備發行新版本時，請在 [`.github/release-notes/`](../.github/release-notes/) 新增以 Git 標籤命名的 Markdown 檔案，列出使用者可感知的新功能與修正，GitHub 會自動將其作為版本說明發佈。

HyperLPA 使用 Kotlin、Jetpack Compose、Miuix 與 `lpac-jni` 建置，
採用 [GPL-3.0](../LICENSE) 授權。第三方授權資訊請參閱 [NOTICE](../NOTICE)。
