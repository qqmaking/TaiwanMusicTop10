# 台灣音樂 TOP 10 V1.4 — 內附 NewPipe 安裝包

只需下載一個主 APK。首次啟動可安裝內附的官方 NewPipe v0.29.3，不需要再上網下載或開啟瀏覽器。主 App 與 NewPipe 仍為兩個獨立 Android 套件，Android 必須要求使用者確認安裝；未使用 root、ADB 或靜默安裝。若已安裝 NewPipe，會略過附帶安裝，不覆蓋既有版本。初次仍須依需要設定 NewPipe 的預設開啟動作為背景播放器。

NewPipe 官方二進位保持原始簽章，於建置前後及安裝前核對 SHA-256。附帶 GPLv3 授權文件與來源資訊： [NewPipe 對應原始碼](https://github.com/TeamNewPipe/NewPipe/tree/v0.29.3)、[來源封存](https://github.com/TeamNewPipe/NewPipe/archive/refs/tags/v0.29.3.tar.gz)、[授權](third-party/NewPipe-LICENSE.txt)、[聲明](third-party/NewPipe-NOTICE.txt)。本 App 非 TeamNewPipe 官方產品。

仍保留每日榜單及快取；即時榜單、全部連播、手機背景播放及附帶安裝的實機行為需驗證。使用直接 SDK 編譯流程；未配置固定簽章時 APK 為測試版，舊版可能須先移除。

下載：https://github.com/qqmaking/TaiwanMusicTop10/releases

## V1.5 開發分支：真正單一 APK

V1.4 保留為可用的備援。另新增 `integrated/` 和獨立 GitHub Actions：從固定 NewPipe v0.28.8 原始碼提交建置，將排行榜設成主畫面，透過同一 App 的背景播放器及播放佇列介面直接播放，移除另裝播放器的需求。沒有內嵌第二個 APK、沒有額外安裝來源權限、不自動開啟瀏覽器。未辨識歌曲改用同一 App 的搜尋畫面。

仍需完成上游 Gradle / SDK 36 建置及實機驗證。若成功，發布頁會附完整 GPL 對應原始碼和簽章驗證後的 APK；不覆蓋已成功發布的 V1.4。測試簽章未固定，仍可能須移除舊測試版。

第一次整合建置的實際錯誤為找不到 platforms;android-37。改用 SDK 36 的 v0.28.8 固定原始碼，確認背景播放器、搜尋、SinglePlayQueue 與 StreamInfoItem API 相容；此上游版本較舊，YouTube 播放仍需實測。V1.4 備援不變。

## V1.6 — 台灣、日本、韓國、全球四榜

整合版主畫面新增四個地區的每日音樂影片排行榜，各十名、獨立快取與背景更新，記住最後選取的地區。更換榜單不會自動中斷既有音樂；點選播放才切換佇列。暫停/繼續按鈕直接綁定同一 App 的 PlayerService，依真實播放狀態更新並保留播放進度。資料來源為 Chartex 轉載 YouTube Charts；榜單可能有發布延遲，不使用其他國家資料冒充。未辨識影片仍可使用內建搜尋。保留 V1.5 已發布版及 V1.4 備援。CI 與實機測試仍需確認。

## V1.7 — 開啟即更新四榜

每次主畫面進入前景時立即更新台灣、日本、韓國、全球榜單，取消原先六小時啟動快取限制。四榜獨立並行抓取，同地區執行中不重複請求。先呈現快取，成功後自動換成有效最新榜單；失敗則保留快取並顯示原因。顯示榜單日期、最近成功取得時間與更新狀態。手動更新按鈕仍保留（更新四榜）。不改變現有播放佇列。實際來源日期由網站決定，不保證今日榜單已發布。CI 與手機測試待確認。
