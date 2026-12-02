# Taiwan Music Top 10 — Brave Android V1.1

台灣每日熱播音樂影片與發燒榜前十名；資料來源為 Chartex 轉載的 YouTube Charts。手機每日背景更新，保留上次有效榜單，並用 Brave 開啟已辨識影片的 YouTube 播放清單。未辨識影片只能逐首搜尋；不會捏造影片 ID。

## 手機使用
1. 安裝 GitHub Actions 產出的 APK 與 Brave Android。
2. Brave 設定 → 媒體 → 背景播放（依版本可能略有不同）。
3. 開啟 App、更新榜單，再按 Brave 播放榜單；第一次可能需要在 Brave 按播放。
4. Brave 負責背景播放；Android 電池限制、YouTube 或 Brave 更新可能影響效果。

## 建置
JDK 17、Android SDK 35、Gradle 8.11.1。執行 gradle :app:testDebugUnitTest :app:assembleDebug。
GitHub Actions 建置檔若可寫入，會在 main push 時自動建置。首次 debug APK 為測試用途；後續正式版請設定固定簽章金鑰，切勿上傳私鑰。

目前尚未驗證即時來源、真實手機的 Brave 背景播放及 APK 安裝。
