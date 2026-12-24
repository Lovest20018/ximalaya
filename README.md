# 珠穆朗玛（Qomolangma）

Qomolangma is an LSPosed module for Ximalaya on Android that skips splash ads and commercial pop-ups, disables recommendation notifications, optionally hides the Drama and VIP bottom tabs, and automatically accepts the privacy agreement on first launch.

## 下载

- [下载最新版本（GitHub Releases）](https://github.com/Lovest20018/ximalaya/releases)
- 已实测喜马拉雅 **10.0.0.3（10835）**，移除了版本硬限制，通过明文符号 Hook + 38 条 DexKit 动态规则兼容后续版本。

## 主要特性（v3.0）

- 统一拦截商业化频控弹窗（含全部 26 个 `CommercialFrequencyControlDialog_*`、后续新增模板及 RN 动态商业化弹窗，仅放行付费卡点与音质/助眠提示）
- 跳过冷启/热启开屏广告、首页/播放页/我的页推广与听歌积分/月票横幅、拦截第三方广告 SDK 预加载与下载服务
- 隐藏底栏「刷剧/视频」「会员」入口并修复隐藏后默认选中与引导遮罩卡顿问题
- 自动同意首次启动隐私协议、自动关闭专属推荐与热点资讯推送

欢迎在 [GitHub Issues](https://github.com/Lovest20018/ximalaya/issues) 提交反馈。

基于 [大侠阿木 / Qomolangma](https://github.com/daxiaamu/Qomolangma) 持续维护 · [第三方组件](LICENSES/NOTICE.md)
