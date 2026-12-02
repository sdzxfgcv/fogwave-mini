# Fogwave Mini

从 [kalarina-bit/Fogwave](https://github.com/kalarina-bit/Fogwave) 提取电台 API 做成的超小体积安卓 APK（无 Gradle、无 AndroidX、无 ExoPlayer，纯 Java + 系统 SDK 直编）。

## v2 改动

- **直播播放修复**：每个电台内置多条直链自动回退；全部失败时按 Radio Browser `stationuuid` 调 API 动态解析 `url_resolved`；本地代理支持 HEAD 探活、播放器重连、ICY 元数据剥离、HLS 分片（含 `EXT-X-MAP` 初始化段），MIME 改为通用类型避免 AAC 被当 MP3。
- **缓存移到「历史播放」**：直播列表只显示电台与码率；播放直播时自动缓存；切到「历史播放」页可看到所有已缓存电台（大小、时间），点击即离线播放。

## 功能

- 14 个立陶宛 / 拉脱维亚电台直播
- 边听边自动缓存，单台上限 100MB
- 历史播放页离线收听，直播失败也会回退到已有缓存
- 后台播放通知 + 暂停/停止控制

## 构建

GitHub Actions 自动构建：`build.sh` 直接用 `aapt2 + javac + d8 + zipalign + apksigner`，产物在本仓库 Releases（`mini-v2`）与 Actions artifacts。

## 缓存位置

`/data/data/cc.fogmini/files/radiocache/<电台id>.audio`，卸载应用会清除。
