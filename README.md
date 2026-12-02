# Fogwave Mini

从 [kalarina-bit/Fogwave](https://github.com/kalarina-bit/Fogwave) 的 `RadioRepository.kt` 提取 14 个电台直播流 API，做成的超小体积安卓 APK（无 Gradle、无 AndroidX、无 ExoPlayer，纯 Java + 系统 SDK 直编）。

## 功能

- 14 个立陶宛 / 拉脱维亚电台直播（含 2 个 HLS）
- 点「直播+缓存」开始播放，音频流经本地代理时就地写入缓存文件（ICY 元数据自动剥离）
- 每个电台缓存上限 100MB；缓存进度在界面实时显示
- 点「离线缓存」直接从缓存文件播放，断网可听；直播失败会自动回退到已有缓存
- 后台播放通知 + 暂停/停止控制

## 构建

GitHub Actions 自动构建：`build.sh` 直接用 `aapt2 + javac + d8 + zipalign + apksigner`，产物在本仓库 Releases（`mini-v1`）与 Actions artifacts。

## 缓存位置

`/data/data/cc.fogmini/files/radiocache/<电台id>.audio`，是连续音频数据，卸载应用会清除。
