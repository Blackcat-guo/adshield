# 净屏 AdShield 设计说明

## 1. 目标

用规则屏蔽 Android 应用内广告，重点是番茄小说里的开屏与激励视频广告；不 Root，不 Hook，不修改目标应用。UI 苹果风格。

## 2. 总体结构

    规则资产(assets/rules/*.txt)
            │  RuleParser
            ▼
       RuleEngine（后缀/精确/通配 + ALLOW 优先 + 分组开关）
            │
            ├── VpnService（仅 DNS 隧道）── DnsProxy ── 命中→NXDOMAIN/0.0.0.0
            │                                    ├─ 未命中→上游 DNS（保护 socket）
            │                                    └─ TrafficStore（实时域名/IP，内存环形缓冲）
            └── AccessibilityService ── SkipMatcher ── 命中→点击「跳过/关闭广告」
                                      └─ 长按 ── AdDomainOverlay（最近域名 → 写规则）

### 2.1 DNS 层

- VpnService 只接管 DNS：addAddress(10.111.222.1/32)、addDnsServer(10.111.222.2)、addRoute(10.111.222.2/32)，IPv6 同理。
- 非 DNS 流量不进入隧道，功耗低、对网速无影响。
- DnsProxy 读取 TUN 中的 IPv4/IPv6 UDP 53 报文，解析问题域名；命中规则时本地构造响应。
- 未命中时通过 protect(socket) 的 UDP socket 转发到上游，带 30 秒缓存；缓存按域名+类型索引、上限 2048 条，规则代际变化时立即清空。
- DNS 转发按线程复用已 protect 的 DatagramSocket，按 DNS id 丢弃迟到响应，避免每次查询新建 socket。
- 分应用：仅选中模式使用 addAllowedApplication，全局模式 addDisallowedApplication(self) 防回环。

### 2.1.1 上游代理（共用其他 VPN）

AdShield 作为唯一 VPN 时，可在“设置 → 上游代理”选择 HTTP 或 SOCKS5，并填写其他 VPN 暴露的本机代理地址（默认 127.0.0.1:7890 / v2rayNG 10808）：

- 强力模式的本地 HTTP 代理在转发前先连接上游代理；
- HTTPS 通过上游的 CONNECT 隧道，HTTP 通过上游的绝对 URI 请求；
- 上游只影响强力模式代理的流量；不遵守系统代理的 App 仍只走 DNS 层。

### 2.1.2 强力模式（HTTP/HTTPS）

- 在 DNS 隧道之外启动本机 HTTP 代理（127.0.0.1:8899），并通过 VpnService.Builder.setHttpProxy 交给系统。
- HTTP 请求读取 Host 头；HTTPS 只读取 CONNECT 的 host:port，命中规则直接返回 403，未命中则原样隧道转发。
- 不做 MITM、不装证书、不解密内容；不遵守系统代理的 App 仍只受 DNS 层保护。

### 2.2 无障碍层

- 只在选中应用（默认番茄小说）内工作；扫描根节点及子节点文本/contentDescription。
- 规则是严格正则：跳过、跳过广告、跳过 5s、5秒 跳过、关闭广告、Skip Ad 等，禁止裸「跳过」二字。
- 点击可点击祖先；必要时用 dispatchGesture 点击节点中心。
- ClickThrottle：同包同文案 1.5 秒一次、每包每分钟最多 8 次。

### 2.2.1 与其他 VPN 共存

Android 同一时刻只允许一个 VpnService 生效，因此本应用提供“兼容其他 VPN”开关：

- 开启后 VpnController.start 直接返回，不抢占 VPN 通道；
- 无障碍广告跳过仍可用；
- “导出规则给其他 VPN”把当前生效的 BLOCK 规则写成域名列表与 Clash payload，供 Clash / Surge / AdGuard 等导入。

### 2.3 规则引擎

- 规则类型：EXACT、SUFFIX（含子域）、WILDCARD（*）。
- ALLOW 白名单优先于 BLOCK；分组可独立开关；用户自定义规则并入 custom 组。
- 支持 hosts（0.0.0.0 example.com）、AdBlock（||example.com^、@@||example.com^）、纯域名、*.example.com、#/! 注释。

### 2.4 智能推荐应用（1.4）

- 纯 Kotlin 的 AdAppClassifier 只使用 PackageManager 可见信号：是否系统应用、是否有启动入口、是否声明 INTERNET。
- 先排除支付/金融、输入法、浏览器、系统工具、无启动入口与不联网应用，再按包名白名单与名称关键词归入阅读/视频/游戏/工具/购物/社区。
- 推荐结果只是默认勾选建议；用户可一键全选推荐项、清空或逐项调整。分类与理由在应用列表中展示。

### 2.5 备份与恢复（1.4）

- BackupPayload 使用 kotlinx.serialization，字段为稳定的蛇形名称，只包含设置（应用选择、规则、白名单、DNS、代理、外观、分组），不含日志与统计。
- 导出通过 SAF CreateDocument 写入用户选择的位置；导入通过 OpenDocument 读取并先校验 schema，再弹确认框后整体恢复并重建规则引擎。

### 2.6 无障碍直达授权（1.4）

- 优先用 android.settings.ACCESSIBILITY_DETAILS_SETTINGS 与组件名 extra 直达本服务的授权页；厂商 ROM 不识别时回退到 ACTION_ACCESSIBILITY_SETTINGS，并带 fragment args 尽量高亮目标服务。
- 失败时 Toast 提示手动路径，不静默失败。

### 2.7 听书收益保护（1.5）

- 背景：番茄的「听书时长」与金币任务由自有业务接口上报；广告域与业务域同属字节域名家族，若订阅规则过宽，可能把听书计时、播放进度或奖励回调一起拦掉。
- 规则层：开启后向 RuleEngine 注入一个 ALLOW 组，放行 `fanqienovel.com`、`fqnovel.com`（后缀）与 `novel.snssdk.com`（精确）。ALLOW 优先于所有 BLOCK，因此用户自定义/订阅规则无法误伤这些业务域；精确放行 `novel.snssdk.com` 不会顺带放行 `pangolin.snssdk.com` 等广告子域。
- 无障碍层：`SkipMatcher` 接收 `rewardGuard` 回调。开启保护且当前包为 `com.dragon.read` 时，如果界面出现「看视频得金币」「观看完整视频解锁听书时长」「金币已到账」等主动激励文案，则本次不自动点击，避免把用户正在走的奖励流程关掉。被动开屏/插屏广告仍按原规则跳过。
- UI：设置页「番茄听书收益」卡片提供开关与「保护自检」；自检会验证关键域是否被拦截、奖励界面是否会被误点。
- 边界：不修改番茄客户端，不伪造请求，也不绕过广告；只保证不误伤业务链路。关闭保护或使用其他 VPN 导出规则时，需要自行保留这些白名单。

### 2.8 实时流量与实时拦截（1.6）

- DnsProxy 与 AdProxy 通过 TrafficSink 上报每次请求：host、DNS 应答 IP、端口、通道（DNS/HTTP/HTTPS）、动作（放行/拦截/缓存/错误）、命中规则、耗时。
- TrafficStore 是纯内存环形缓冲（默认 400 条），250ms 批量发布一次 StateFlow，避免每个 DNS 查询都触发 Compose 重组；支持暂停、清空与按时间窗口取最近候选。
- RuleRuntime 使用 AtomicLong 代际：任何规则重建都会让 DnsProxy 清空 DNS 缓存，设置页的拦截/放行立即生效，不再等待 30 秒 TTL。
- 实时页提供速率/采样/拦截计数、搜索、动作筛选、暂停刷新、清空，以及每行「拦截 / 放行」直接调用 DomainRule 写入并重建引擎。
- 统计与日志改为内存先更新、1.2 秒防抖批量落盘；清空日志会取消待写回调并删除文件。

### 2.9 长按识别广告域名（1.6）

- 无障碍配置新增 typeViewLongClicked；开启「长按识别广告域名」时，长按事件不参与自动点击节流，只读取事件源文本与 TrafficStore 最近 8 秒的请求。
- AdDomainHeuristics 只用于浮层排序与「疑似广告」标记：穿山甲/广点通/Google Ads 等强特征加权，ad/ads 段与 advert/track 等弱特征次之，不参与实际拦截判断。
- 浮层使用 TYPE_ACCESSIBILITY_OVERLAY（无需悬浮窗权限），按域名去重、按分数与时间排序，最多 7 条；点「拦截 / 放行」写入对应名单并重建规则引擎，Toast 提示结果，15 秒无操作自动关闭。
- 边界：屏幕元素与域名无法保证一一对应，浮层只是把最近经过 VPN 的候选域名交给用户判断；不会自动拦截长按元素，也不会结束当前页面。

## 3. 功能清单

- 首页：防护开关、今日/累计拦截、跳过计数、体检、暂停 10 分钟、番茄小说入口、最近拦截。
- 强力模式开关：DNS + HTTP/HTTPS 代理拦截，切换后自动重启防护。
- 域名管理：规则页“域名”页签汇总拦截日志中的域名/IP，可逐个切换拦截/放行或移除，也可手动添加。
- 兼容其他 VPN：开启后不启动本机 VPN，只保留无障碍跳过；规则可导出为域名列表 / Clash YAML 给其他 VPN。
- 规则：内置分组开关、自定义规则、白名单、URL 订阅导入、规则自检。
- 应用：全局/仅选中、搜索、逐应用勾选；一键选择推荐应用；无障碍未开启时的直达授权入口。
- 实时：实时域名/IP、速率/采样/拦截计数、搜索、动作筛选、暂停、清空、就地拦截/放行；切到「拦截记录」查看历史日志、Top 域名与统计。
- 长按识别：应用页面长按列出最近 8 秒域名，按广告特征排序，一键拦截/放行并立即生效。
- 设置：主题（跟随系统/浅/深）、上游 DNS、拦截响应、自动更新开关、系统设置入口、备份/恢复、导出诊断、清空统计、免责声明、版本与隐私说明。
- 通知栏常驻状态 + 暂停/停止快捷操作；快捷设置磁贴。
- 诊断导出到 下载/DSH-Go/adshield/adshield-diag-*.txt（MediaStore，无需存储权限）。

## 4. 关键文件

- core/Rules.kt：规则模型、UI 规则模型
- core/RuleMatcher.kt / RuleParser.kt / RuleEngine.kt：匹配与解析
- core/SkipMatcher.kt：跳过按钮匹配
- core/AdAppClassifier.kt：应用分类与推荐
- data/TrafficStore.kt：实时流量环形缓冲与批量发布
- core/AdDomainHeuristics.kt：长按浮层的广告域名启发式
- data/BackupCodec.kt：设置备份编解码
- util/AccessibilityLauncher.kt：无障碍授权页直达
- vpn/AdProxy.kt：强力模式本地 HTTP/HTTPS 代理与请求解析
- vpn/DnsCodec.kt / DnsProxy.kt / AdShieldVpnService.kt：DNS 隧道与模式装配
- skip/SkipAccessibilityService.kt：无障碍点击与长按事件
- skip/AdDomainOverlay.kt：长按识别浮层（TYPE_ACCESSIBILITY_OVERLAY）
- data/SettingsStore.kt / StatsStore.kt / RuleRepository.kt：设置、统计、规则
- ui/AppViewModel.kt + ui/：状态与界面

## 5. 限制与后续

- Private DNS/HTTPDNS 可绕过 DNS 拦截；后续可增加 SNI/IP 黑洞增强模式（需要完整 TUN + 用户态 TCP，成本高）。
- 无障碍点击受厂商 ROM 限制；需在系统设置手动开启。
- 订阅解析在主线程外执行，超大列表（>4MB）截断。
- 实时列表只保留内存中的最近 400 条，进程被回收后清空；历史日志仍由 StatsStore 持久化。
- 长按识别依赖无障碍事件；部分 ROM 或自绘页面可能收不到 TYPE_VIEW_LONG_CLICKED，此时可改用规则页手动添加域名。
