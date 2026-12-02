# Taiwan Music Top 10 — Brave Android V1.2

台灣每日熱播音樂影片榜與發燒榜。使用 Brave 開啟已辨識的 YouTube 影片或播放清單，由 Brave 管理背景播放。

## 手機安裝
查看 [Releases](https://github.com/qqmaking/TaiwanMusicTop10/releases) 的 APK，或從 [Actions](https://github.com/qqmaking/TaiwanMusicTop10/actions) 成功建置下載 TaiwanMusicTop10-APK artifact。
安裝 Brave 並開啟背景播放。未辨識歌曲可手動搜尋；保留最近有效榜單。

## 雲端建置
JDK 17、Android SDK 35 / build-tools 35.0.0，執行 bash tools/build-apk.sh。
不依賴 Gradle、Maven、Jsoup 或 JUnit，內建純 Java 解析測試。
GitHub Actions 自動執行測試、APK 簽名驗證與預發佈。
未配置私密固定簽章時產出 -test.apk，僅供測試，不同建置可能無法直接覆蓋。
固定簽章可配置 GitHub Actions secrets MUSIC_KEYSTORE_B64、MUSIC_STORE_PASSWORD、MUSIC_KEY_ALIAS、MUSIC_KEY_PASSWORD。不可將私鑰上傳到公開儲存庫。
即時來源、全部影片 ID 與實機背景播放仍需驗證。
