# 净屏 · AdShield

一个用规则屏蔽广告的 Android 应用（免 Root）。UI 为 iOS 风格，所有规则与记录只保存在本机。

公开仓库：<https://github.com/Blackcat-guo/adshield>

## 功能

- **DNS 规则拦截**：通过系统 VpnService 建立“仅 DNS”本地隧道，命中规则的广告域名直接返回 NXDOMAIN / 0.0.0.0。
- **强力模式（HTTP/HTTPS）**：在 DNS 之外启动本机 HTTP 代理，按 HTTP Host / HTTPS CONNECT 主机名拦截广告请求；HTTPS 不解密内容，也不安装证书。
- **番茄视频广告规则**：单独的内置分组，覆盖穿山甲核心 API（pangolin*.snssdk.com）与头条广告域（ad.toutiao.com 等），不封番茄正文域。
- **视频/开屏广告自动跳过**：无障碍服务识别「跳过 / 关闭广告」按钮并自动点击，带节流防误触。
- **听书收益保护（1.5 新增，默认开启）**：把番茄业务与阅读接口（`fanqienovel.com`、`fqnovel.com`、`novel.snssdk.com`）放在 ALLOW 最高优先级，避免订阅/自定义规则误伤听书时长和金币上报；遇到「看视频得金币 / 解锁听书时长」等主动激励页面时不自动点击，避免奖励流程被关掉。
- **无障碍直达授权（1.4 新增）**：设置页与应用页的「去授权」会直接拉起系统无障碍授权页，并尽量定位到「净屏 · 广告跳过」；失败时回退到无障碍列表。
- **一键选择推荐应用（1.4 新增）**：本机离线分析已安装应用，自动勾选阅读、视频、游戏、工具、购物、社区类；跳过支付、银行、浏览器、输入法与系统应用。推荐仅供参考，可再手动调整。
- **备份与恢复（1.4 新增）**：把应用选择、规则、白名单、DNS、外观等偏好导出为 JSON，换机或重装后一键恢复。
- **域名测试（1.4 新增）**：在规则页输入域名，即时查看当前规则引擎的判断结果与命中的规则，不发起真实请求。
- **分应用过滤**：默认只对番茄小说（com.dragon.read）生效，可切换为全局，或只过滤勾选的应用。
- **规则可扩展**：内置穿山甲、番茄视频、优量汇、快手、百度、通用广告分组；支持自定义域名规则、白名单、URL 订阅导入（hosts / AdBlock 语法）。
- **域名管理**：规则页“域名”页签汇总拦截日志中的域名/IP，可逐个切换“拦截/放行”或移除，也可手动输入域名/IP 指定。
- **兼容其他 VPN**：Android 同时只能运行一个 VPN。开启“兼容其他 VPN”后本应用不启动 VPN，只保留无障碍跳过；可把当前规则导出为域名列表 / Clash YAML 给其他 VPN 使用。
- **上游代理（共用 VPN）**：强力模式下可把 HTTP/HTTPS 流量转给其他 VPN 的本机代理（HTTP/SOCKS5，如 Clash 7890、v2rayNG 10808），实现 AdShield 做唯一 VPN、其他 VPN 负责出站。
- **可验证**：内置规则自检、拦截日志、番茄小说体检、一键导出诊断到 下载/DSH-Go/adshield/。

## 下载

- GitHub Releases：[净屏 AdShield v1.5.0](https://github.com/Blackcat-guo/adshield/releases/tag/v1.5.0)（debug 签名 APK，仅供个人测试）。
- 也可以自行构建，APK 输出：`app/build/outputs/apk/debug/app-debug.apk`（当前版本 1.5.0）。

## 安装

1. 安装 APK。
2. 打开「净屏」，按首页提示授予 VPN 与通知权限。
3. 系统设置 → 无障碍 → 开启「净屏 · 广告跳过」；也可以直接在应用内点「去授权」。
4. 首页打开「防护」开关。
5. 需要 HTTP/HTTPS 级拦截时，到「设置 → 强力模式」开启，防护会自动重启。
6. 在「应用」页点「一键选择推荐应用」，或手动勾选需要过滤的应用。
7. 规则页 →「域名」可查看拦截到的域名/IP，并指定拦截或放行；「域名测试」可先验证规则。
8. 同时用其他 VPN 时：
   - 想让 AdShield 做唯一 VPN、把流量交给其他 VPN 出站：先让其他 VPN 以本机代理模式运行（Clash 混合端口 7890 / v2rayNG 10808），再在「设置 → 上游代理」选 HTTP 或 SOCKS5、填主机端口并保存，最后开启强力模式。
   - 如果对方必须做系统 VPN：开启「兼容其他 VPN」（AdShield 不启动 VPN），再用「导出规则给其他 VPN」把规则导入对方。

## 番茄小说验证

详见 [docs/FANQIE_VALIDATION.md](docs/FANQIE_VALIDATION.md)。核心步骤：

1. 应用内「应用」页确认勾选番茄小说（默认已勾选）。
2. 设置 →「番茄听书收益」，确认「听书收益保护」开启，点「保护自检」应提示已生效。
3. 打开番茄小说，观察开屏广告是否被自动跳过。
4. 进入阅读页，确认正文/图片正常加载（说明没有误杀内容域名）。
5. 进入听书页播放 10 分钟，确认听书时长正常计时；触发「看视频得金币 / 解锁听书时长」时，确认奖励页面不会被自动点掉。
6. 回到净屏「日志」页，确认出现穿山甲/优量汇等广告域名拦截记录，以及「跳过」记录。

## 构建

环境：JDK 17、Android SDK 34。项目默认使用本机 Gradle 发行版；如用系统 Gradle，请保证版本兼容 AGP。

    cd adshield
    /root/gradle-dist/gradle-8.14.3/bin/gradle :app:assembleDebug

运行单元测试：

    /root/gradle-dist/gradle-8.14.3/bin/gradle :app:testDebugUnitTest

> 本项目在无沙箱的手机 Ubuntu 环境开发，构建配置通过 `~/.gradle/gradle.properties` 的 `android.aapt2FromMavenOverride=/usr/bin/aapt2` 使用系统 aapt2。普通桌面环境通常不需要这一项。

## 项目结构

    app/src/main/java/com/jingping/adshield/
      core/       规则解析、匹配、跳过规则、广告应用分类
      data/       设置、统计、规则仓库、备份编解码
      vpn/        DNS 隧道、DNS 编解码、HTTP/HTTPS 代理
      skip/       无障碍自动跳过服务
      ui/         Compose 界面、iOS 风格组件与 ViewModel
      util/       无障碍跳转、导出、快捷开关、诊断
    app/src/main/assets/rules/   内置规则
    docs/       设计、规则来源与番茄验证说明

## 限制

- 强力模式依赖应用是否遵守系统代理；不遵守代理的 App 仍只受 DNS 层拦截。HTTPS 只匹配 CONNECT 主机名，不做 MITM，因此看不到加密后的 URL 路径。
- 使用 Private DNS（DoT）或 App 内 HTTPDNS 的广告请求可能绕过 DNS 层；此时依靠强力模式与无障碍跳过兜底。
- Android 同一时间只允许一个 VpnService；需要与其他 VPN 共存时使用「兼容其他 VPN」或「上游代理」。
- 不修改、不破解番茄小说客户端；所有处理都在本机完成，不上传数据。
- 「听书收益保护」只保证不误拦番茄业务域、不自动关闭主动激励页面，不能保证番茄一定发放奖励；奖励规则以番茄官方为准。若关闭该保护，看广告解锁听书时长或金币可能因广告域被拦截而失败。
- 无障碍点击只匹配明确按钮文案，不会点击正文；仍建议先在小范围应用内验证。

## 免责声明

本项目仅供个人学习、技术研究与自用。请遵守你所在地区的法律法规及目标应用的服务条款。使用本工具可能影响部分应用的正常功能，由此产生的一切后果由使用者自行承担。完整条款见 [DISCLAIMER.md](DISCLAIMER.md)。

## 许可证

[MIT](LICENSE)
