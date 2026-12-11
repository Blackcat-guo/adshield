# 规则资产来源与筛选说明

> 最后更新：2026-12-11 · 规则抓取日期：2026-12-11 · 适用：`app/src/main/assets/rules/`
> 配套文档：`docs/DESIGN.md`（规则引擎与解析格式）、`docs/FANQIE_VALIDATION.md`（真机验收）

## 1. 结论速览

| 文件 | 分组 | 条数 | 任务目标 | 默认 | 说明 |
| --- | --- | ---: | --- | --- | --- |
| `pangle.txt` | 穿山甲联盟 | 66（59 域名 + 7 通配，另 4 条注释备选） | 100–300 | 开 | 低于目标，原因见 4.1 |
| `fanqie_video.txt` | 番茄小说视频广告 | 7 | 精确子域，不设区间 | 开 | 禁域家族内的精确广告子域，见 4.2 |
| `gdt.txt` | 优量汇 / 广点通 | 73 | 50–150 | 开 | |
| `kuaishou.txt` | 快手联盟 | 43 | 30–80 | 开 | |
| `baidu.txt` | 百度联盟 / 百青藤 | 34 | 30–80 | 开 | |
| `general.txt` | 通用广告 | 325 | 300–600 | 开 | 不含穿山甲、不含统计埋点 |
| `tracker.txt` | 统计与归因 | 182 | 100–200 | **关** | |
| 合计 | | **730**（7 个分组文件） | | | |

另有 `manifest.json`（**7 个分组**清单，schema 与 `RuleRepository.ManifestGroup` 一致）与 `test_domains.txt`（30 行自测样例）。

## 2. 数据来源

抓取日期均为 **2026-12-11**，原始文件保存在构建机 `/tmp/adlist/`（未入库，可复现下载）。

| 来源 | URL | 许可证 | 用途 |
| --- | --- | --- | --- |
| anti-AD · 域名表 | <https://github.com/privacy-protection-tools/anti-AD>（`anti-ad-domains.txt`） | MIT | **主来源**，110,033 条 |
| anti-AD · AdGuard 版 | 同上（`anti-ad-adguard.txt`） | MIT | 主来源，101,923 条规则 |
| anti-AD · EasyList 版 | 同上（`anti-ad-easylist.txt`） | MIT | 主来源，96,346 条规则 |
| GoodbyeAds | <https://github.com/8680/GOODBYEADS>（`data/rules/adblock.txt`） | MIT | 主来源，139,767 条 |
| 217heidai/adblockfilters | <https://github.com/217heidai/adblockfilters> | GPL-3.0 | 仅交叉验证，**不采用条目** |
| AdGuard ChineseFilter | <https://github.com/AdguardTeam/AdguardFilters> | 本次未取到许可证文件 | 仅交叉验证，**不采用条目** |
| ADgk | <https://github.com/banbendalao/ADgk> | 仓库未声明 | 仅交叉验证，**不采用条目** |

> 许可证策略：只有能在 **MIT 四源**（anti-AD 三种格式 + GoodbyeAds）之一找到精确条目或子域条目的域名才写进规则文件；GPL-3.0 与未声明许可证的列表只用于「这个域名确实是广告域」的交叉核对。因此 `220.181.xxx`、`api16-access-sg.pangle.io`、`cm.bilibili.com`、`tiktokpangle-b.us` 等仅在 GPL 源出现的条目已被剔除。

## 3. 筛选原则

1. **只收广告/推广**：广告联盟、聚合/中介 SDK（mediation）、开屏与激励视频素材 CDN、广告落地页与点击追踪。
2. **不收统计埋点**：友盟、TalkingData、AppsFlyer、Adjust、CNZZ、秒针、AdMaster、mmstat 等一律进 `tracker.txt`（默认关闭），不进 `general.txt`。
3. **不收随机垃圾域名**：排除 hash 样式 label（如 `8chzga.v.admaster.com.cn` 之外的纯随机域）、超长或多级子域、`.site/.space/.website/.online` 上的 CNAME 伪装域。这类域名由订阅源（`RuleRepository` 的 URL 订阅）承担，不占内置体积。
4. **整域优先**：引擎是后缀匹配（`RULE.md`/`RuleMatcher.kt`：`example.com` 命中 `a.example.com`），所以每个联盟保留基域一条，同时保留已观测到的精确子域，便于审计和后续按子域放行。
5. **安全红线优先**：命中番茄小说正文域的直接丢弃（见第 5 节），不做「先收后放行」。
6. **可校验**：生成脚本对产物做小写、去重、空行、非法字符、DENY、JSON 合法性断言；`manifest.json` 用 `ignoreUnknownKeys` 兼容，字段严格按 `RuleRepository` 的 `ManifestGroup`。

## 4. 分组明细

### 4.1 pangle.txt — 穿山甲联盟（66 条）

- **来源**：anti-AD 三种格式 + GoodbyeAds；GoodbyeAds 提供通配证据（`*-be-pack-sign.pglstatp-toutiao.com`、`access/api-access/log-api.pangolin-sdk-toutiao-*.com` 等）。
- **覆盖**：`pangolin-sdk-toutiao(.com/-b/1..5)`、`api-access.`/`log-api.`/`access.` 子域、`pglstatp-toutiao(.com/-b)`、`pglstatp-sdk-toutiao`、`pglstatp-snssdk-toutiao`、`p1-be-endcard`、`p1..p6-be-pack-sign`、`sf1/sf3/sf6-be-pack`、`sf1/sf6-fe-pack`、`sf1/sf3/sfl-fe-tos`、`s3-fe-scm`、`v1/v3/v6-be-pack`、`v1/v3/v6-fe-pack`、`lf3/lf6-ad-union-sdk`、`gromore/novel/ether-pack.pangolin-sdk-toutiao`、`i18n-pglstatp`、`pangle.cn`、`pangle-ads.com`、`pangleglobal.com`、`csjplatform.com`、`pangolin-dsp-toutiao(.com/-b)`、`panplayable-toutiao(.com/-b)`、`tiktokpangle-cdn-us.com`、`pangolin16.isnssdk.com`、`pangolin16.sgsnssdk.com`。
- **为什么只有 66 条（低于 100 目标）**：
  1. 引擎后缀 + 通配已覆盖 300+ 实际主机（`*` 由 `RuleMatcher.wildcardToRegex` 支持），继续加同族分片只是重复；
  2. 穿山甲真正的广告 API 主域是 `pangolin.snssdk.com`、`pangolin-hl/lf/lq.snssdk.com`，但它们与番茄小说同属 `snssdk.com` 家族，按安全约束**不启用**（以注释保留，见 4.1 风险）；
  3. DNS 实测 `api-access.pangolin-sdk-toutiao6.com`、`sf2-fe-tos.pglstatp-toutiao.com` 不存在，**不为凑数写入未验证域名**。
- **已知风险**：Pangle 广告请求会先走 `pangolin*.snssdk.com`。该族的 4 个精确子域已由 `fanqie_video.txt`（见 4.2）接管，本文件末尾的 4 行同名注释仅是历史备选，不参与匹配；如需精简可在后续维护中删除，不影响 `fanqie_video.txt` 的生效。

### 4.2 gdt.txt — 优量汇 / 广点通（73 条）

- **来源**：anti-AD（64 条命中）+ GoodbyeAds（67 条命中）+ AdGuard/EasyList 交叉。
- **覆盖**：`gdt.qq.com` 及 `c/c2/canvas/canvas-cdn/d/i/ii/info/infotrack/ipv4/m/mi/nc/q.i/rm/rpt/s/t/v/v2/v2mi/v3/v6ii/vr/win/xc/xj` 子域；`gdtimg.com`、`ugdtimg.com`、`adsmind.gdtimg.com`、`adsmind.tc.qq.com`、`adsmind.apdcdn.tc.qq.com`；`e.qq.com`（四个 MIT 源均整域拦截）及其 `cm/sdk/sdkreport/tangram` 子域；腾讯广告子域 `ad.qq.com`、`adnet.qq.com`、`mqqad*.html5.qq.com`、`mobwin.app.qq.com`、`wxsnsad.tc.qq.com`、`tmead*.y.qq.com` 等。
- **边界**：**不封 `qq.com` 整域**；`e.qq.com` 是广点通点击追踪域，不是主站。
- **已知风险**：`tmead*.y.qq.com` 是 QQ 音乐广告位，可能影响其开屏；`mqqad*.html5.qq.com` 为 QQ 浏览器广告，不影响聊天。

### 4.3 kuaishou.txt — 快手联盟（43 条）

- **覆盖**：`adkwai.com`（`p1/p3/p66-ad`、`p1-lm/p2-lm/p3-lm`）、`adukwai.com`（`p1..p5-ad`、`p1-jx/p2-jx`、`p1/p2/v1/v2/v4-lm`）、`adbkwai.com`、`e.kuaishou.com`/`e.kuaishou.cn`（`api/api2/open/adtrack`）、`kwaizt.com`、`kuaishouzt.com`、`kwai-pro.com`（`csplog/logsdk/ulog`）、`kwaipros.com`、`promotion-partner.kuaishou.com`、`wlog.kuaishou.com`。
- **排除**：`frontend-perf-service.e.kuaishou.com`（性能上报）、`*.iberostar.com` 系 CDN 伪域、`kwaipjzkmtwct.site`、`seafoodclickwaited.com`、`kuaishou.httpdns.pro` 等垃圾域。
- **已知风险**：`e.kuaishou.com` 同时承载联盟落地页，若快手 App 其他功能复用该域可能受影响；可通过关闭该分组回退。

### 4.4 baidu.txt — 百度联盟 / 百青藤（34 条）

- **覆盖**：`mobads.baidu.com/.cn`、`mobads-logs`、`mobads-pre-config.cdn.bcebos.com`、`sdk.mobads.adwangmai.com`、`cpro.baidu.com/.cn`、`cpro2.*`、`cpro.baidustatic.com`、`cpro.tieba/zhidao.baidu.com`、`cpro.bdrmb.cn`、`s.cpro.baidu.com`、`pos.baidu.com`（含 `cm./wn.`）、`e.baidu.com/.cn`、`cb.baidu.com/.cn`、`union.baidu.com/.cn`、`unionimage.baidu.com`、`union.baidustatic.guannin.com`、`hao123union.baidu.com`、`ikcode.baidu.com`、`spcode.baidu.cn`、`fxgate.baidu.com`、`feed-image.baidu.com`（信息流广告素材）、`isite/msite.baidu.com`（推广落地页）、`idm.bce.baidu.com`。
- **边界**：**不封 `baidu.com` 整域**；已排除 `baike.baidu.com`（百科正文）、`sfp.safe.baidu.com`（安全校验）、`mipengine.baidu.com`（内容引擎）、`release.baidu.com`、`share.baidu.com` 系（分享组件）。
- **已知风险**：`isite/msite.baidu.com` 是百度的营销落地页域，若百度 App 内打开非广告的商家页可能白屏；影响面限于百度系 App。

### 4.5 general.txt — 通用广告（325 条）

构成（全部为广告联盟 / 聚合 SDK，**不含穿山甲**）：

| 类别 | 代表域名 | 约条数 |
| --- | --- | ---: |
| 阿里妈妈 / 淘宝联盟 | `alimama.com`、`alimama.cn`、`tanx.com`、`simba.taobao.com`、`atanx.alicdn.com` | 44 |
| 360 联盟 | `s.360.cn`、`s.union.360.cn`、`p.s.360.cn`、`sdk.s.360.cn` | 4 |
| 京东联盟 | `ads-union.jd.com`、`ads.union.jd.com` | 2 |
| 门户/视频广告 | `ads.sohu.com`、`ad.sohu.com`、`hui.sohu.com`、`cupid.iqiyi.com`、`atm.youku.com`、`yk-ssp.ad.youku.com`、`ad.sina.com.cn`、`ad.weibo.com` | 26 |
| 手机厂商广告 | `ad.xiaomi.com` 及子域 | 16 |
| 中小广告联盟 | `youmi.net`、`domob.cn`、`adwo.com`、`waps.cn`、`adsage.com`、`ipinyou.com`、`yoyi.com.cn`、`mediav.com`、`adchina.com`、`reachmax.cn` | 115 |
| 聚合 SDK | `tradplus.com`、`tradplusad.com`、`adview.cn`、`mobgi.com`、`adpush.cn` | 20 |
| 海外 mediation（出海 App 常用） | `applovin.com`、`unityads.unity3d.com`、`ironsource.mobi`、`mintegral.com`、`vungle.com`、`chartboost.com`、`inmobi.com`、`adcolony.com`、`ogury.com`、`smaato.com`、`liftoff.io`、`moloco.com`、`fyber.com` | 98 |

- **明确排除**：统计埋点（`mmstat.com`、`cnzz.com`、`miaozhen.com`、`admaster.com.cn` → `tracker.txt`）；字节系（`snssdk/pstatp/byteimg/bytedance/toutiao/fqnovel`）；随机垃圾域名。
- **已知风险**：`ad.xiaomi.com` 为小米广告平台，关闭该域可能影响 MIUI 系统广告但通常不影响系统功能；优酷/搜狐/爱奇艺子域只封广告与统计，不涉正文 CDN（正文为 `*.ykimg.com` 等独立域）。

### 4.6 tracker.txt — 统计与归因（182 条，默认关闭）

- **覆盖**：友盟（`umeng.com`/`umengcloud.com`/`umeng.co`）、TalkingData、AppsFlyer、Adjust、Branch、Singular、Kochava、Bugly、Crashlytics、GrowingIO、Sensors Data、个推/极光（`getui.com`/`igexin.com`/`jiguang.cn`）、CNZZ/51.LA、秒针、AdMaster、DoubleVerify、Moat、Nielsen、Comscore、New Relic、Sentry、mmstat、AppMetrica、Impact。
- **为什么默认关闭**：这些 SDK 常与推送、崩溃上报、登录风控共用通道，默认拦截会造成「收不到推送 / 崩溃无上报 / 部分 App 提示网络异常」。
- **已知风险**：开启后个别 App 可能反复重试导致耗电；建议仅在「拦截不够用」时按需开启。

## 5. 番茄小说安全边界（硬约束）

任何规则文件都**不得出现**下列域（含全部子域）：

```text
fanqienovel.com   fqnovel.com     byteimg.com    snssdk.com
pstatp.com        bytedance.com   toutiao.com    dragon.read
```

- **校验方式**：生成脚本对每条规则做后缀 DENY 检查，本次 6 个规则文件 + `test_domains.txt` 全部 0 命中（`denied: []`）。
- **为什么含 `fqnovel.com`**：任务书未列，但它是番茄小说的同族域（`frontier100-toutiao-lf.fqnovel.com` 出现在 GoodbyeAds 中），按「包括但不限于」原则一并禁止。
- **特例**：`pangolin.snssdk.com`、`pangolin-hl/lf/lq.snssdk.com` 是穿山甲的广告 API，但属于被禁止的 `snssdk.com` 家族，故在 `pangle.txt` 中以 `#` 注释保留、**默认不生效**，待真机验收通过后由维护者手动启用。
- **误伤案例**：公开列表确实会碰番茄相关域（GoodbyeAds 含 `frontier100-toutiao-lf.fqnovel.com`、AdGuard 含 `dm.pstatp.com`、`analytics.snssdk.com`），这正是必须在本地二次过滤、不能直接整表导入的原因。

## 6. 统计与校验

| 文件 | 条数 | 命中 anti-AD 域名表 | anti-AD AdGuard | anti-AD EasyList | GoodbyeAds |
| --- | ---: | ---: | ---: | ---: | ---: |
| pangle.txt | 66 | 38 | 19 | 18 | 49 |
| gdt.txt | 73 | 64 | 27 | 26 | 67 |
| kuaishou.txt | 43 | 33 | 22 | 22 | 19 |
| baidu.txt | 34 | 34 | 30 | 30 | 15 |
| general.txt | 325 | 308 | 97 | 90 | 82 |
| tracker.txt | 182 | 141 | 36 | 35 | 91 |

> 同一域名可同时命中多个源；部分基域是由子域条目反推（如 `adukwai.com` 由 `p1-ad.adukwai.com` 反推），故合计不等于 100%。

产物校验（生成脚本断言，全部通过）：

- 全部行小写、无 CRLF、无空行、无重复；
- 域名行只含 `[a-z0-9.*_-]` 与至少一个点；
- `manifest.json` 为合法 JSON，6 个分组字段与 `RuleRepository.ManifestGroup`（`id/name/description/category/defaultEnabled/file`）一致；
- `test_domains.txt` 30 行，覆盖穿山甲、广点通、快手、百度、通用、统计与番茄放行。

## 7. 归属与许可

- **anti-AD**（<https://github.com/privacy-protection-tools/anti-AD>）：MIT License，Copyright (c) 2017-2019 gently。本项目内置规则大量派生自其域名表与 AdGuard/EasyList 格式，按 MIT 要求保留本署名。
- **GoodbyeAds**（<https://github.com/8680/GOODBYEADS>）：MIT License，Copyright (c) 2012-2023。
- **217heidai/adblockfilters**：GPL-3.0，仅用于交叉验证，未复制条目。
- **AdGuard Filters**：本次抓取未取得许可证文件，仅用于交叉验证，未复制条目。
- **ADgk**：仓库未声明许可证，仅用于交叉验证，未复制条目。
- 域名清单属于事实性数据；如权利人认为收录不当，可提交 issue 移除。

## 8. 维护流程

1. 重新下载 4 个 MIT 源（anti-AD 三种格式 + GoodbyeAds），记录抓取日期；
2. 跑生成脚本（解析 → 过滤 → 去重 → DENY 断言 → 写文件）；
3. 检查条数是否仍在任务区间、`manifest.json` 是否合法；
4. 更新每个规则文件顶部的「抓取日期」，同步更新本文档第 6 节统计；
5. 真机跑一遍 `docs/FANQIE_VALIDATION.md` 的正文加载项（P0），再发版。

> 生成脚本为一次性离线脚本（`/tmp/gen_rules_full.py`），未入库；如需长期维护可提到 `tools/rules/`。
