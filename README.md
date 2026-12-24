<p align="center">
  <img src="assets/logo.png" width="120" alt="珠穆朗玛 Plus Logo" />
</p>

# 珠穆朗玛 Plus（Qomolangma Plus）

Qomolangma Plus is an LSPosed module for Ximalaya on Android that skips splash ads and commercial pop-ups, disables recommendation notifications, optionally hides the Drama and VIP bottom tabs, and automatically accepts the privacy agreement on first launch.

## 下载与说明

- [下载最新版本（GitHub Releases）](https://github.com/Lovest20018/ximalaya/releases)
- 独立包名：`io.github.lovest20018.qomolangma`（与上游原版区分，在 LSPosed 仓库与模块列表中可清晰辨识；首次安装建议停用或卸载原包名模块避免重复 Hook）
- 已实测喜马拉雅 **10.0.0.3（10835）**，移除了版本硬限制，通过明文符号 Hook + 38 条 DexKit 动态规则兼容后续版本。

## 主要特性（v3.2）

- 全新应用标识、Logo 与卡片化设置界面：**珠穆朗玛 Plus / Qomolangma Plus**，支持浅色/深色主题与 LSPosed 实时状态展示
- 统一拦截商业化频控弹窗（含全部 26 个 `CommercialFrequencyControlDialog_*`、后续新增模板及 RN 动态商业化弹窗，仅放行付费卡点与音质/助眠提示）
- 跳过冷启/热启开屏广告、首页/播放页/我的页推广与听歌积分/月票横幅、拦截第三方广告 SDK 预加载与下载服务
- 隐藏底栏「刷剧/视频」「会员」入口并修复隐藏后默认选中与引导遮罩卡顿问题
- 自动同意首次启动隐私协议、自动关闭专属推荐与热点资讯推送

欢迎在 [GitHub Issues](https://github.com/Lovest20018/ximalaya/issues) 提交反馈。

基于 [大侠阿木 / Qomolangma](https://github.com/daxiaamu/Qomolangma) 持续维护 · [第三方组件](LICENSES/NOTICE.md)
