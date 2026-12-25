# 拾光账本

随手记账的安卓 app。清新手帐风，数据全部存在本机。

当前进度：**2.4.0** —— M1 的骨架、Room、手动记账、首页、账单、统计、日历，加上 **一键记账**（悬浮球 + 截屏识别）、
**AI 识别**、**账户管理 / 分类管理 / 账单导入导出**、**多账本**、**设置页**（字号、周起始日、隐藏金额、隐私说明 / 开源许可 / 意见反馈）、
**备份与同步**（本地自动备份：开关 + 频率 + 保留份数 + 一键恢复，云同步页签先占位）、
**单笔消费排行**（统计页当月单笔支出前十），
以及 **手帐视觉体系**（奶油纸、胶带贴纸、账单按天分卡）。
1.9.1 修的是悬浮球转屏位置错乱，1.9.2 补了 AI 余额查询和日历跨天修复，1.10.0 上多账本和 Room 真实迁移，2.0.x 上设置页，2.1.0 上备份与同步（详见对应小节）。

## 界面

2.3.0 实机截图（模拟器 1080×2400，演示数据；统计页含带金额的近 7 天折线图、单笔消费排行与最近 6 个月支出）：

<table>
<tr>
<td align="center"><img src="docs/screenshots/home.png" width="210"><br>首页</td>
<td align="center"><img src="docs/screenshots/bills.png" width="210"><br>账单</td>
<td align="center"><img src="docs/screenshots/stats.png" width="210"><br>统计</td>
<td align="center"><img src="docs/screenshots/calendar.png" width="210"><br>记账日历</td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/mine.png" width="210"><br>我的</td>
<td align="center"><img src="docs/screenshots/backup.png" width="210"><br>备份与同步</td>
<td align="center"><img src="docs/screenshots/settings.png" width="210"><br>设置</td>
<td></td>
</tr>
</table>

<details>
<summary>原型设计稿（手帐风 12 屏 + 备份与同步专稿 + 单笔消费排行专稿）</summary>

![原型总览](prototype/overview.png)

![备份与同步原型](prototype/backup.png)

![单笔消费排行原型](prototype/stats-rank.png)

</details>

## 怎么跑

```bash
# 需要 JDK 17 和 Android SDK（compileSdk 34）
./gradlew assembleDebug
adb install -r app/build/outputs/apk/release/shiguang-v2.4.0-release.apk
```

debug 默认只打 `arm64-v8a`（约 30MB）；要在 x86_64 模拟器上跑，用 `./gradlew assembleDebug -PwithEmulator=true`（约 60MB）。

`local.properties` 里的 `sdk.dir` 指向本机 SDK，换机器要改（该文件不入库）。

签名：debug 和 release 都使用本地 `keystore/shiguang.jks`（同一把 key，覆盖安装不会报签名不一致），**签名文件和口令都不进仓库**，自己发版时在本地配好即可。

## 结构

```
app/src/main/java/com/shiguang/ledger
├─ LedgerApp.kt              单例容器，持有 Repository
├─ MainActivity.kt           单 Activity + Compose
├─ data/
│  ├─ Money.kt               金额（分）、时间、类型常量、账户类型文案
│  ├─ entity/                RecordEntity（含 ledgerId）/ CategoryEntity / AccountEntity / LedgerEntity
│  ├─ dao/                   RecordDao（含联表 VO）、CategoryDao、AccountDao（含余额统计）、LedgerDao
│  ├─ AppDatabase.kt         Room 数据库（version 2，含 1→2 多账本迁移）
│  ├─ SeedData.kt            首启播种的 49 个分类、4 个账户（含 1.8 追加的那批）
│  ├─ io/                    LedgerBackup（JSON 编解码，带账本名）、LedgerCsv（CSV 编解码）、
│  │                         BackupStore（SAF 文件夹读写 + 文件名解析 + 文案）、BackupManager（备份/清理/恢复/到点补跑）
│  ├─ prefs/QuickPrefs.kt    一键记账的开关、样式、透明度、停靠位置（DataStore）
│  ├─ prefs/ProfilePrefs.kt  头像（DataStore；老版本的账本名只用于升级时搬到第一本账）
│  ├─ prefs/LedgerPrefs.kt   当前账本 id（DataStore）
│  ├─ prefs/SetupPrefs.kt    「一次性升级做没做」的开关（默认分类补种、多账本引导）
│  ├─ prefs/SettingsPrefs.kt 设置页偏好：字号倍率、周起始日、隐藏金额（DataStore）
│  ├─ prefs/BackupPrefs.kt   备份偏好：自动开关、频率、保留份数、文件夹 uri、上次备份时间（DataStore）
│  └─ repo/                  LedgerRepository（含导入合并、判重）
├─ service/
│  ├─ QuickBallService.kt        常驻悬浮球（前台服务 + WindowManager）
│  ├─ LedgerAccessibilityService.kt  读屏 + 截图（只在点球时用）
│  └─ QuickBus.kt                悬浮球与确认卡之间的开关
├─ ocr/
│  ├─ ScreenAnalyzer.kt      三级降级：节点文本 → 截图 OCR → 失败
│  ├─ PaymentParser.kt       屏幕文字 → 金额/商户/时间/分类（纯函数）
│  ├─ MlKitOcr.kt            离线中文 OCR（ML Kit bundled 版）
│  └─ LlmClient.kt / AiRecognizer.kt  模型识别（文本路由 + 视觉兜底）
└─ ui/
   ├─ LedgerRoot.kt          4 个 Tab + NavHost（含账户 / 分类 / 数据 / 多账本 / 设置 / 备份六个二级页）
   ├─ theme/                 手帐风色板、手写字体、AppFontScale（全 App 字号倍率）
   ├─ component/             LedgerCard、虚线、胶带、金额、键盘、BallStyles、RecordText、EmojiPicker、ConfirmDialog
   └─ page/                  home / record / bills / stats / calendar / mine / quick / settings / backup
```

## 几条硬约定

1. **金额只存 `Long` 分**。任何地方不许出现 `Double`/`Float` 参与金额计算，展示时才用 `Money.format()`。
2. **账户余额不冗余**，一律「初始余额 + 收入 − 支出」实时算，删改记录不会算错。
3. **分类用归档不删**，避免历史记录的 `categoryId` 悬空。
4. **`RecordEntity.externalId` 是给 M2 自动记账留的去重键**，手工记账为 null。
5. **Room 迁移必须是真的**。`fallbackToDestructiveMigration` 已移除；改表结构就升版本号 + 写 `Migration`，并在 `app/schemas/` 留 schema。
6. **一键记账不改表结构**。识别结果进确认卡，用户点保存才写 `records`（`source = AUTO`、`merchant` 有值），所以不需要 pending 表。
7. **账单按账本隔离，账户和分类全局共用**。所有账单查询都带 `ledgerId`，Repository 里统一按当前账本 `flatMapLatest`；新增记账自动落当前账本，别绕过 Repository 直接写 DAO。

## UI 的唯一真源

`prototype/index.html`（手帐风 12 屏原型）。当前 6 个页面——首页、记一笔、账单、统计、日历、我的——已按原型的 01/03/04/05/07/08 屏逐屏对齐。

- 色值 / 字号 / 圆角全在 `ui/theme/`（`Color.kt` 直接取自原型的 `:root`），页面里不许写死颜色
- 通用外壳在 `ui/component/Components.kt`：纸卡、虚线、胶带、便利贴、三宫格小卡、汇总条、环形图、折线、键盘、分类格
- 原型里另有 6 屏（待确认、预算、账户、分类管理、自动记账、月度总结）依赖 M2 的数据能力，暂未落地

## 一键记账（怎么实现的）

**用户视角**：我的 → 快捷记账 → 一键记账，开开关、给两个权限，屏幕上多一枚小球；付完款点一下，弹确认卡，改完点保存。

**代码链路**

```
点小球 → ScreenAnalyzer.analyze()
           ① LedgerAccessibilityService.dumpNodes()  读「当前活动的应用窗口」的文字 + 坐标
              置信度 ≥78 就用（瞬时、最准）
           ② 不够 → captureScreen() 截图 → MlKitOcr 离线识别（同样带坐标）
           ③ 两路取置信度高的那条，商户互补
           ④ 都不行 → 带失败原因跳手动补
        → PaymentParser.parse(nodes, 屏宽, 屏高) 抽 金额/商户/时间/来源/建议分类
        → QuickConfirmActivity 确认卡（可改）→ repo.addRecord(source = AUTO)
```

### 识别为什么准（v1.2 重写过一次）

第一版是纯文本匹配，拿真机付款页一测就崩：24.43 认成 83.00、0.01 认成 768.00、商户认成「中国移动」。三个根因：

1. **读了整块屏幕而不是当前窗口**。`flagRetrieveInteractiveWindows` 会把状态栏、通知栏、输入法、后台应用的残留窗口一起交给你。现在是 `windows` 里只挑 `TYPE_APPLICATION && isActive`，且排除 `com.android.systemui` 和自己的包。
2. **取最大数字当金额**，「支付」两个字就命中了「支付时间」那行，日期被当成钱。现在改成**给候选打分**，权重按可靠度排：紧邻 `¥` > 紧邻「实付/合计/到手」> 字号排名 > 位置 > 小数位；日期行整行不参与，单号/卡号/数量/百分比/原价全部扣分剔除。
3. **丢了坐标**。金额几乎总是整页字号最大的一块，商户几乎总在金额正上方，这两条最强的信号纯文本给不了。

所以 `UiNode`（文字 + `boundsInScreen`）是这条链路的地基，OCR 返回的也是 `UiNode`（用 `line.boundingBox`），两路复用同一个 `PaymentParser`，不存在"节点一套规则、OCR 另一套"。

**两个必须躲开的坑**

- WebView / ScrollView 的根节点会报一个几乎整屏高的边界框，文字是页面标题。聚行时若拿它当容差基准，整页文字会被并成一行，字号和"上方/下方"全部失效（这个 bug 曾让商户稳定认成 Chrome 的 `Switch or close tabs`）。现在聚行容差有 70px 绝对上限，且高度超过屏高 30% 的容器节点直接不参与商户判定。
- 不能只看出现「退款」二字判收入——付款详情页底部常有「可在支持的商户扫码退款」，一命中就把支出记成收入。只认「退款成功 / 已收款 / 收款成功 / 已退款」这类"动作已完成"的说法。

排障时把 `ScreenAnalyzer.DEBUG_LOG` 改成 `true`，logcat 里能看到读到的每一块文字和它的坐标、以及金额命中的依据（`关键词「实付」 重复出现`）。

**几条实现约束**

- `minSdk` 还是 26，但截图识别要 API 30（`AccessibilityService.takeScreenshot`）。低版本只走节点文本，并在 UI 上直说。
- 没用 MediaProjection：Android 14 起每次新会话都要重新弹授权框，点球先弹授权等于把体验做废。
- OCR 用 ML Kit **bundled** 版（模型打进 APK，不依赖 GMS，国内机器能跑）。代价是体积：native 库每个 ABI 10MB+，release 只留 `arm64-v8a` / `armeabi-v7a`，包体约 33MB。
- 解析规则里 `商户关键词 → 分类名` 必须和 `SeedData.expenseCategories` 对得上，否则落到「其他」。
- 页面被 `FLAG_SECURE` 时截不到图，会走失败兜底，这是系统行为不是 bug。
- 悬浮球不做开机自启，但打开 App 时会按开关状态把服务拉起来；系统强杀后无障碍可能需要在设置里重新勾一次。

**悬浮球「点一下」分两步（1.3.0）**

贴边收起后露在屏幕内的是 24dp（原来 13dp，一条窄缝手指根本点不准）。这一下**只负责把球滑出来，不识别**；再点一下才去读屏。贴边的窄条误触概率比正常点高得多，一下就把确认卡糊上来会打断手上正在做的事。滑出后 4 秒没人动，自己再收回去。

顺带补了两道超时：`takeScreenshot` 在某些状态下（连续截图过快、防截屏页面）既不回调成功也不回调失败，不设超时会把球卡在转圈；现在截图 2.5 秒、整轮识别 9 秒，超了就走「手动补一笔」。停在账本自己的页面上时直接返回一句人话，不再白等一轮 OCR。

## 识别：默认交给 AI（1.5.0）

本地那套规则在**金额**上够用（五个平台真机都过），但**商户、商品、支付方式、分类**认不出来——那是语义问题，
关键词表穷举不完，平台一改版就崩。1.5.0 起识别**默认走 AI**（`QuickPrefs.Ai.enabled` 默认 true），
本地规则退居兜底。

**链路**

1. 读无障碍节点文字 → 文字少于 6 块（WebView / 小程序常这样）就补一次截图 OCR
2. 文本路由：把「纵坐标 + 文字」连同本地初判一起发给模型，9 秒超时
3. 缺金额或缺商户、且允许上传截图 → 视觉路由（缩到 720 宽 JPEG），14 秒超时
4. 都失败 → 退回本地结果，确认卡照出，金额手动补

**合并策略（改过）**：模型给了金额就用模型的；只有两边差到 3 倍以上（模型把原价/优惠当实付）才退回本地。
商户 / 备注 / 支付方式 / 分类 / 收支方向全部信模型，时间也信它读到的页面时间。

**字段**：金额、商户、备注、分类、支付方式、时间——确认卡上六个字段**都能改**。
备注是「买了什么」（商品名、订单标题、套餐名），和商户（钱付给谁）分开存：`records.note` 存备注，
`records.merchant` 存商户，备注为空时回落到商户名，账单列表不会出现空白行。

**支付方式**：映射到已有的账户表（微信 / 支付宝 / 银行卡 / 现金），模型返回的「零钱、花呗、储蓄卡」
会收敛到对应的那个。图标用真实品牌 logo（`res/drawable/ic_brand_wechat.xml` / `ic_brand_alipay.xml`，
VectorDrawable + 品牌色 tint），不再是 💚💙 这种看不懂的 emoji；其余账户继续用 emoji。
`ui/component/PayBadge.kt` 统一渲染，一键记账、记一笔的账户行与选择弹窗共用。

**配置**（设置页 → 一键记账 → AI 识别）：开关、模型厂商、API Key、模型、接口地址、是否允许上传截图、测试连接。
默认指向 DeepSeek（`https://api.deepseek.com` + `deepseek-flash`，文本与视觉一个 Key 走两条路），
2.4.0 起可切换通义千问 / Kimi / 智谱 GLM / 硅基流动 / 自定义，见「多模型厂商接入（2.4.0）」。
没填 Key 时设置页会挂一条黄条提示，点球时 toast 一句「这次先用本地识别」，不影响记账。

**实现要点**

- `ocr/LlmClient.kt`：HttpURLConnection + org.json，不引 OkHttp/Retrofit。走 `response_format={"type":"json_object"}`，
  prompt 里带 `json` 字样和样例（DeepSeek 的硬性要求）；2.4.0 起厂商不认 `response_format` / `temperature`
  返回 400/422 时会自动去掉这两个字段重试一次。JSON 模式下模型可能返回一串空格，按失败处理并回退。
- `ocr/AiRecognizer.kt`：提示词（含 note / pay 字段规则）、图片压缩、结果解析（金额可能是字符串、类型可能是中文）、
  `combine`（文本+视觉互补）、`merge`（与本地结果合并）。分类白名单取 `SeedData`，不在名单里的丢弃。
- 超时：截图 2.5s / 文本 9s / 视觉 14s / 整轮 30s。
- `res/xml/network_security_config.xml`：默认禁明文 HTTP（Key 走 http 等于送人），只对 `127.0.0.1` /
  `localhost` / `10.0.2.2` 开口，方便模拟器跑 mock；真机上必须填 https。
- 关掉 AI 开关，App 不发任何网络请求（权限申请了但代码路径进不去）。

**怎么验证的**：`C://Users//52752//AppData//Local//Temp//paytest//mock_ai.py` 起 OpenAI 兼容假接口，
接口地址填 `http://10.0.2.2:8900`、Key 随便填。实测：拼多多页 → 金额 26.50、商户「AI测试小店」、
备注「全铜角阀 4分」、分类「日用」、支付方式「微信」（模型说微信）；
微信页 → 0.01；确认卡改成支付宝后保存，账单页显示「全铜角阀 4分 · 16:25 · 支付宝 -26.50」。
（早期「金额差 3 倍就退回本地」的规则已在 1.7.0 删掉，见下一节。）

## 字段顺序、账本资料、悬浮球外观（1.6.0）

**账目在列表里怎么读**：商户 → 备注 → 支付方式 → 时间。

- 标题是**商户**（钱付给谁），副行是「备注 · 支付方式 · 时间」（首页在前面再加 `12-06`）
- 这套规则只在 `ui/component/RecordText.kt`（`recordTitle` / `recordMeta` / `recordMetaWithDay`），
  首页、账单、日历三个列表共用，别再各写一套
- 老数据没有商户时退回备注，再退回分类名，不会出现空白行
- 记一笔 / 单笔编辑页的字段顺序也是商户、备注、支付方式、时间，四个都能改；「账户」这个词在 UI 上统一叫**支付方式**
  （底层还是 `accounts` 表：微信 / 支付宝 / 银行卡 / 现金）

**账本资料**：`data/prefs/ProfilePrefs.kt`（DataStore `profile`）存账本名和头像。

- 我的页那张粉卡点一下开弹层：12 个表情头像任选 + 名称（≤14 字）；保存即时生效
- 首页手写大标题也读这个名字，长名字单行省略
- 默认「大哥的账本」+ 🐰，头像用表情而不是图片资源，跨设备渲染一致

**悬浮球 10 款外观**：`ui/component/BallStyles.kt` 是一张规格表（形状 / 圆角 / 渐变 / 描边 / 字符 / 字号），
服务层用 `GradientDrawable` 画、设置页用 Compose 画，两边同源，所以预览和屏幕上的球一定一致。

| # | 名字 | 长相 |
|---|---|---|
| 0 | 珊瑚球 | 粉色渐变圆 + 白 ¥（默认） |
| 1 | 便签 | 米黄小方 + ✏️ |
| 2 | 光点 | 白点 + 青环，最不挡视线 |
| 3 | 极简 | 白底红描边 + 红 ¥ |
| 4 | 墨黑 | 深墨渐变圆 + 白 ¥ |
| 5 | 抹茶 | 奶绿渐变 + 深绿 ¥ |
| 6 | 纸胶带 | 杏色小方 + 「记」 |
| 7 | 朱印 | 朱红方印 + 白「账」 |
| 8 | 夜灯 | 淡紫渐变 + 🌙 |
| 9 | 拿铁 | 棕调渐变 + ☕ |

**坑**：Compose 的 `Brush.verticalGradient` 至少要两个色标，单色样式（光点/极简）必须走 `SolidColor`，
否则一进设置页就 `IllegalArgumentException: colors must have length of at least 2` 崩掉。

## 金额只认模型 + 长账本名自适应（1.7.0）

**淘宝订单页金额认错，根因有三条，都在 `ocr/AiRecognizer.kt`：**

1. `merge()` 里「模型与本地差 3 倍以上就退回本地」。本地的金额打分是给支付宝/微信那种
   极简支付页调的，淘宝订单页一屏就有原价、券后价、运费、优惠，本地很容易挑中「原价」；
   一旦模型读对了（实付 26.5）而本地错成 199，3 倍校验反而把**正确值盖成错误值**。规则已删除：
   模型给了金额就用模型的，只有模型返回 null 才用本地兜底。
2. `hintOf()` 把本地算出来的金额当成「初判」写进提示词，模型很容易顺着这个错数字往下写。
   现在提示词里只保留「来源应用」这种模型自己看不到的元信息，金额、商户一律不喂。
3. `byText()` 按纵坐标只取前 80 行。淘宝/京东订单页文字块动辄上百个，
   「实付款」通常在页面下半部，直接被截掉——模型只能拿上半页的标价去猜。
   改成 `pickLines()`：含实付/合计/应付/金额/¥/店铺等关键词的行全留，其余均匀采样，上限 160 行。

**提示词同步加固**：`amount` 规则里点名「实付款 / 实付 / 应付 / 支付金额 / 到手价」优先，
「原价 / 划线价 / 商品总价 / 优惠 / 立减 / 券后价 / 运费 / 红包 / 积分抵扣 / 单号 / 卡号尾号」一律不算；
电商页单价×数量减优惠加运费才是实付；`¥199 − ¥20` 取净额。

**首页标题字号自适应**：`HomeHeader` 换成 `BoxWithConstraints`，按「可用宽度（扣掉右上便签 116dp）
÷ 字数」反算字号，夹在 13~34sp 之间；14 字的名字也能一行显示完整，不再被截成「大哥的账…」。

**怎么验证的**（模拟器 + `paytest/mock_ai2.py`，假接口返回可指定金额）：
- mock 返回实付 26.5 → 卡片 ¥26.50 / 优衣库官方旗舰店 / 男装 摇粒绒立领外套 / 购物 / 支付宝 / 12月12日 20:41
- 抓取请求体确认：提示词里已无本地金额，`实付款`「¥26.50」两行完整送达模型
- mock 故意返回原价 199（本地算的是 26.5，差 7.5 倍）→ 卡片照显示 **¥199.00**，证明回退逻辑确实没了

## 账户管理、分类管理、导入导出（1.8.0）

**账户管理**（我的 → 账户管理）

- 列表带**实时余额**：初始余额 + 收入 − 支出，`AccountDao.observeStats()` 一条 SQL 算完（`AccountStat.balanceCents`），
  不落冗余字段，删改任何一笔都不会算错
- 新增 / 编辑：图标（表情池 90+ 个，分组）、名称（≤12 字）、类型（现金 / 储蓄卡 / 信用卡 / 虚拟账户）、初始余额（可填负数，信用卡欠款）
- 删除 = **归档**（`archived = 1`）：历史账单还能联表显示原账户名；至少留一个，否则记账页没得选
- 重名直接拦住（`saveAccount` 里查 `!archived` 的同名账户），导入、统计、识别都按名字对齐，重名一定出乱子

**分类管理**（我的 → 分类管理）

- 支出 / 收入两栏，格子右上角是「用了几笔」，改动只影响以后记账选什么
- 新增 / 编辑：图标 + 名称（≤8 字）；新建时可以选记在支出还是收入，**编辑时类型锁死**（改类型会让老账单挂错边）
- 删除同样是归档；`saveCategory` 遇到「以前删过的同名分类」会**复活**它而不是新建，
  否则会撞 `(name, type)` 唯一索引，`OnConflictStrategy.IGNORE` 会静默失败

**默认分类补了一批**（不动原有的）

| | 原有 | 追加 | 现在 |
|---|---|---|---|
| 支出 | 22 个 | 外卖 🛵 / 零食 🍿 / 水果 🍎 / 打车 🚕 / 加油 ⛽ / 停车 🅿️ / 快递 📮 / 理发 💇 / 家具 🛋️ / 维修 🔧 / 订阅 📺 / 学费 🎓 / 母婴 🍼 / 烟酒 🍺 | 36 |
| 收入 | 8 个 | 稿费 ✍️ / 分红 🏦 / 利息 💹 / 收租 🏠 / 中奖 🎰 | 13 |

补种只在**名字+类型都不存在**时插入，追加在末尾（`sortOrder` 接最大值），原有分类的名字、图标、顺序一个都没动。
靠 `SetupPrefs.defaultsV2Done` 保证只跑一次：用户以后删掉的新分类不会被强塞回来。
这就是 `AppDatabase` 版本号仍是 1 的原因——**只加数据不改表**，不需要迁移，也不会清库。

**导入导出**（我的 → 数据导入导出）

- **导出 CSV**：`日期,时间,类型,金额,分类,支付方式,商户,备注`，带 UTF-8 BOM（Windows Excel 不乱码），金额不带千分位
- **导出完整备份（JSON）**：账户（含初始余额、类型、图标）+ 分类 + 全部账单，`app: "shiguang-ledger"` 自我标识
- **导入**：一个入口，按内容自动判断 JSON / CSV；走 SAF（`CreateDocument` / `OpenDocument`），**不申请存储权限**
- 导入是**合并**不是覆盖：账户、分类按名字对齐（缺的新建、归档的复活），账单按指纹判重。
  同一个文件导两次，第二次全是「跳过 N 笔重复」——所以没有「选错就把账清空」这种风险
- 指纹 = `秒级时间 + 收支 + 金额 + 分类 id + 账户 id + 备注 + 商户`。**时间按秒**是有意的：
  CSV 那一列只有 `13:10:35`，毫秒必丢，按毫秒比会把自己导出的 CSV 再导回来时多出一笔

**两个坑**

1. SAF 的 `openOutputStream(uri, "wt")` 是文本模式，会把 `\n` 再翻成 `\r\n`，CSV 里就成了 `\r\r\n`。必须用 `"w"` 按字节写。
2. Windows 版 Excel 另存的 CSV 常是 **GBK**。导入先按 UTF-8 严格解码（`CodingErrorAction.REPORT`），
   失败才退回 GBK，否则中文全是问号。

**实测**（模拟器 release，1.8.0）：旧库升级后分类从 30 → 49、原有分类顺序不变；新增账户（🏦 / ICBC / 储蓄卡 / 1500.50）后
总资产与列表即时刷新，删除后回到 4 个账户；分类新建（💼 / SideBiz / 收入）与删除都正常；
导出 CSV（116 B，`\r\n`，BOM 正确）、JSON（4.5 KB）到 Downloads，JSON 内容含账户 + 分类 + 账单；
同一份文件再导回时提示「跳过重复」，账单数不变。

## 手帐视觉体系（1.9.0）

功能一行没动，只重做了皮。设计稿在 `prototype/ui-v2.html`（三档力度对比），最终按「最高档 + 账单按天分卡」落地。

**色板**（`ui/theme/Color.kt`）

| 角色 | 值 | 用在哪 |
|---|---|---|
| 纸 | `#FBEFDB` / `#FDF6E8` / `#FFFCF4` | 页面底 / 次级纸 / 卡片 |
| 纸边 | `#F5E4CB` | 卡片 1dp 描边，白卡有边才不像浮着 |
| 墨 | `#54423A` / `#9C8577` / `#C0AE9D` | 正文 / 次要 / 极淡 |
| 珊瑚 | `#D9695F` + `#FFDCD6` / `#F6C9C1` | 支出、主按钮、选中 |
| 薄荷 | `#4FAE9B` + `#D8F0E8` | 收入 |
| 陶土 / 抹茶 / 雾蓝 / 奶黄 | `#D9825F` `#8CAE74` `#7C9FD1` `#FCEBC8` | 胶带、贴纸、小卡 |

`pastels` 从 4 色扩到 6 色，分类 emoji 底色按 id 取模，同屏不再撞色。

**装饰元件库**（新建 `ui/component/Decor.kt`，全部自绘、零图片资源）

- `WashiTape(style)` — 撕边胶带：`TornTapeShape` 等价 clip-path，两端不规则缺口；6 种样式（珊瑚/薄荷斜纹、雾蓝竖纹、奶黄圆点、紫格、陶土渐变）
- `StickerIcon(emoji, tint)` — 贴纸图标：白底 + 彩底 + 假投影 + 极淡轮廓，`corner` 可把菜单图标做成圆角方贴
- `MarkerHighlight` — 荧光笔衬在金额下半部（`-1°` 轻微歪，像手画的）
- `Modifier.handUnderline()` — 标题下 5 段贝塞尔波浪线
- `Modifier.dogEar()` — 卡片右下折角
- `StampBadge(lines)` — 虚线圆印章（「12月 已记账」「已记 N 天」）
- `CoffeeRing` — 咖啡杯印（极淡圆环，贴在页角）
- `PolaroidCard` — 拍立得（白框 + 照片区 + 手写 caption + 可选角贴）

**各页动了什么**

- 首页：左边缘竖贴胶带、右上便签、咖啡印、月份印章、三张小卡各自微旋转、金额荧光笔、最近支出整块白卡（顶部压胶带 + 右下折角）、底部手写落款
- 账单：筛选改手帐索引页签（上圆下方、选中压胶带）；**按天分卡**——一天一张白卡，`DayHeader`（日期 + 今天/昨天 + 当天支出）在卡外，首日卡顶压薄荷胶带
- 我的：拍立得封面（头像 + 「拾光 · 2026 冬」+ 右下印章）、菜单图标全改贴纸、底部手写落款
- 记一笔：金额下划线改手绘波浪、保存按钮手写体、分类选中压陶土小胶带、「更多」改虚线圈
- TabBar：左上压珊瑚胶带、选中图标背后垫一张歪纸片底

**两个性能坑（都是踩过才换掉的）**

1. `Modifier.shadow` 的实时模糊在模拟器 SwiftShader 上单帧 10s+。全部换成 1.2~1.8dp 偏移的 `drawRoundRect` 假投影，观感几乎一致。
2. 纸纹一开始是每帧画几千个圆点，直接拖到 10s 首帧。改成**预烘 36dp 位图 + `ImageShader(TileMode.Repeated)`**，上屏只 `drawRect` 一次。现在滚动 50th ≈ 129ms / 90th ≈ 300ms。

**装饰不压交互的规矩**

胶带、印章、咖啡印一律放在留白或卡片外沿：顶栏按钮（返回 / 设置 / 模板）左右各留 30dp 禁放区；标题行的胶带只贴屏幕左边缘（`offset(x = -32dp)`，视觉上从页面外伸进来一条）；卡片顶部的胶带高度不超过卡片内 padding。列表页底部 `contentPadding = 74dp`，滚到底不会被 TabBar 咬掉半张卡。

**实测**（模拟器 release，1.9.0 / versionCode 10）：首页空态与 3 笔数据、记一笔、账单按天分卡、我的（滚到底）、统计、日历、账户管理、分类管理全部无崩溃；`gfxinfo` 帧统计正常。

## 悬浮球转屏（1.9.1）

**现象**：竖屏切横屏，球留在旧坐标上跑到屏幕中间；把它挪到边缘再切回竖屏，球直接看不见了，得再转回横屏才出现。

**根因**：`QuickBallService` 的 `LayoutParams.x/y` 存的是绝对像素，而服务没监听配置变化。屏幕宽度一变，旧坐标就失效——竖屏右边的 `x` 丢到横屏画布上落在中间，横屏的 `x` 丢回竖屏直接超出右边界。窗口又带着 `FLAG_LAYOUT_NO_LIMITS`，越界系统不纠正，所以表现是「看不见」而不是「被拉回来」。

**做法**（`service/QuickBallService.kt`）

1. `onConfigurationChanged` → `relayoutForScreen()`，350ms 后再补一次，防个别 ROM 回调里还是旧尺寸
2. 横向不再复用绝对 `x`：只保留「偏左/偏右」语义，`x` 由新宽度重算（收起状态一并算）
3. 纵向按 `旧y / 旧高 × 新高` 等比搬，再 clamp。改完顺手 `savePlace`，服务重启后不会跳回旧方向的坐标
4. `screenSize()` 主用 `displayMetrics`（应用可用区域，与原贴边视觉一致）；仅当横竖方向与 `wm.maximumWindowMetrics` 矛盾时才采信物理尺寸兜底
5. 拖动补边界 clamp（`dragMaxX/dragMaxY` 在 ACTION_DOWN 算一次），球拖不出屏幕
6. `showAfterCard()` 挂回球之前先 `relayoutForScreen(force = true)`，盖住确认卡那段空窗期里转过屏的情况

**验证**：`assembleRelease` 通过。真机转屏待实测。

## 余额查询、日历「今天」跨天失效（1.9.2）

**AI 配置页看余额**

设置页 → 一键记账 → AI 识别卡片里新增「模型账户余额」块，点「查看余额」请求
`GET {接口地址}/user/balance`（`Authorization: Bearer {API Key}`，即
`curl -s https://api.deepseek.com/user/balance -H "Authorization: Bearer sk-..."` 等价物），
返回 `total_balance` 大字展示、`is_available` 状态、`充值 / 赠送` 明细和查询时间；按钮随后变成「刷新」，
每次点都重新请求实时余额。Key 或接口地址一改，旧余额立刻清空，避免串台。
实现仍在 `ocr/LlmClient.kt`（新增 `balance(cfg)`），不引新依赖；接口不支持（404）或鉴权失败（401）
都换成一句人话显示在卡片里。

**日历「今天」判断错位**

现象：今天周二，点周一却显示「今天」，点周二反而不算今天。
根因不是星期表头偏移，而是 `CalendarViewModel` 在构造时把 `LocalDate.now()` 存成了 `val`：
ViewModel 会跨 Tab、跨后台存活，App 前一天打开过、第二天回到日历页时，「今天」还是昨天。
修复：`todayFlow` 改为可推进的状态，页面 `ON_RESUME` 时刷新，停留页面每 30 秒对一次表；
跨天后本月数据、`今天` 高亮、`今天 / 昨天` 文案、漏记天数一起重算，原选中项若是旧「今天」或已跨月则自动落到新的一天。

## 多账本（1.10.0）

**用户视角**：我的 → 多账本 → 新建「出差账本」（选图标、起名）→ 自动切过去。之后首页、账单、统计、日历、我的页的「已记录 N 天 / N 笔」都只看当前账本；在管理页点另一本即可切换，首页大标题跟着变成当前账本名。删除账本会连里面的账单一起删，至少留一本。

**口径**

- **账单隔离**：`records.ledgerId` 归属账本；所有列表 / 汇总 / 统计 / 日历 / 连续天数 / 撤销最近一笔都按当前账本过滤。
- **账户和分类共用**：出差刷的也是微信 / 支付宝，账户余额按全部账单实时算，不会因为切账本变少；分类管理也是同一套。
- **当前账本**：`LedgerPrefs`（DataStore `ledger`）只存一个 id；如果它指向已删账本，自动回落到第一本。
- **新建自动切换**；重名拦住（≤14 字，和首页标题自适应口径一致）；编辑弹层里可改名字和图标，删除入口也在里面。
- **一键记账 / 记一笔**：`repo.addRecord()` 内部取当前账本，调用方不用传；`undoLatest()` 也只撤当前账本最近一笔。
- **导入导出**：CSV 只导 / 只导当前账本；JSON 完整备份带 `ledgers` 数组和每笔的 `ledger` 名，导入按账本名对齐（没有的新建），老备份没有 `ledger` 字段就落到当前账本；判重指纹加上了 `ledgerId`，不同账本的同额同秒账单不会被误判重复。

**数据库迁移（1 → 2）**

- 新建 `ledgers` 表 + `index_ledgers_sortOrder`，插入 id=1 的默认账本（占位名「日常账本」）。
- `records` 加 `ledgerId INTEGER NOT NULL DEFAULT 1` + 索引，老账单全归到默认账本。
- 启动时 `LedgerApp` 用 `SetupPrefs.ledgerBootstrapped` 只跑一次：把老版本 `ProfilePrefs` 里的账本名（如「大哥的账本」）搬到第一本账上；之后改名不会再被覆盖。
- `AppDatabase` 版本升到 2，`addMigrations(MIGRATION_1_2)` 替换掉 `fallbackToDestructiveMigration()`，升级不清库。`app/schemas/.../2.json` 由 KSP 导出。

**改了哪些文件**

- 新增：`data/entity/LedgerEntity.kt`、`data/dao/LedgerDao.kt`、`data/prefs/LedgerPrefs.kt`、`ui/page/mine/LedgerManagerScreen.kt`、`ui/page/mine/LedgerManagerViewModel.kt`
- 改动：`RecordEntity` / `RecordDao`（全部查询带 `ledgerId`）、`AppDatabase`、`LedgerRepository`（账本 CRUD + 当前账本 flow + 导入导出）、`LedgerBackup`、`LedgerApp`、`LedgerRoot`、`MineScreen` / `MineViewModel`、`HomeScreen` / `HomeViewModel`、`DataTransferScreen` / `DataTransferViewModel`
- 首页 / 账单 / 统计 / 日历 / 记一笔 / 确认卡的 ViewModel 一行没改：它们调的还是 `repo.observeXxx()`，切换账本由 Repository 内部 `flatMapLatest` 自动重查。

**验证**：`assembleDebug` 通过；`2.json` 的表结构、索引、`ledgerId` 默认值与迁移脚本逐项核对一致。（真机升级 / 切换待实测。）

## 设置页（2.0.0 / M2）

**入口**：我的 → 右上角「设置 ⚙」。

- **字体大小**：小 / 标准 / 大 / 特大四档（倍率 0.9 / 1.0 / 1.15 / 1.3），改完立即生效。实现是 `AppFontScale` 把 `SettingsPrefs.fontScale` 乘到 `LocalDensity.fontScale` 上，全 App 的 sp 一次生效；主界面、一键记账设置页和确认卡都套了这层。
- **周起始日**：周一 / 周日，默认周日（保持原日历表头）。只影响日历：表头顺序和 1 号的偏移按 `(dayOfWeek - weekStart + 7) % 7` 重算，`CalendarViewModel` 直接订阅 `weekStartFlow`，改完日历立刻重排。
- **隐藏金额**：开关打开后，首页（大金额、三张小卡、最近支出列表）和账单页（汇总条、每天的小计、每笔金额）显示 `****`；点任意一处金额临时显示 5 秒，再点重新计时，到点自动遮回去。
- **关于**：版本号（读 `BuildConfig.VERSION_NAME`）、隐私说明（从「我的」页搬过来的那段，弹层展示）、开源许可（MIT 全文 + Ma Shan Zheng 字体 OFL 说明，弹层可滚动）、意见反馈（跳 GitHub Issues）。
- 「我的」页原来的隐私说明卡片和「意见反馈」占位入口已移除，避免两处重复。

**新增 / 改动文件**

- 新增：`data/prefs/SettingsPrefs.kt`、`ui/theme/AppScale.kt`、`ui/page/settings/SettingsScreen.kt`
- 改动：`MainActivity` / `QuickSettingsActivity` / `QuickConfirmActivity`（套字号倍率）、`CalendarViewModel` / `CalendarScreen`（周起始日）、`HomeScreen` / `BillsScreen`（隐藏金额）、`Components.LedgerRow`（金额可单独点）、`MineScreen` / `LedgerRoot`（设置入口与路由）、`app/build.gradle.kts`（版本 2.0.0 / versionCode 14）

**验证**（模拟器实测，x86_64 包）：设置页四档字号切换与特大字号下各页排版、周一表头与 12 月 1 日偏移正确、隐藏金额遮罩与点金额 5 秒后自动恢复、隐私 / 许可弹层、意见反馈跳转 Chrome 均正常。

**2.0.1 微调**：标准字号档下把副标题、说明、右侧状态值等小字整体上调一档，主文字不动——`LType.Meta` 10→11.5、汇总条标签 9.5→11 / 数值 12.5→13、日历与账单日期头 11.5→12.5 / 相对日 9→10.5 / 当日支出 9~9.5→11、日历提示 9→10.5、「已记录」9.5→11、一键记账副行 9→10.5、菜单右侧值 9.5→11。对比图见 `_mockups/font-size-compare.html`。

## 备份与同步（2.1.0）

**入口**：我的 → 备份与同步（右侧状态：`未开启` / `已开启 · 3 天前` / `上次 3 天前`，自动备份开着时显示薄荷绿）。页面分「备份 / 同步」两个页签，同步先占位（「云同步还在路上」）。

- **自动备份**：开关 + 频率四档（每天 / 每 3 天 / 每周 / 每月，默认每周）+ 保留份数三档（3 / 5 / 10，默认 5）。关掉时频率置灰不可选。开关打开时把 `lastAutoAt` 记成当前时间，「下次自动备份」从那一刻往后算一个周期。
- **不常驻后台**：自动备份在 `MainActivity.onResume` 里检查（`BackupManager.maybeAutoBackup`），距上次自动备份超过设定间隔才真的跑，跑完 toast「已自动备份 · N 笔」。没到点只是一次 DataStore 读。
- **备份文件夹**：系统文件夹选择器（`OpenDocumentTree`）选一次、`takePersistableUriPermission` 长期记住，不申请存储权限。没选过文件夹时，开自动备份或点「立即备份」会先弹选择器，选完接着做。
- **备份内容**：复用 `LedgerRepository.exportBackup()` 的 JSON 完整备份（全部账本 + 账户 + 分类 + 账单），和「数据导入导出」同格式、能互相恢复。
- **文件名**：`拾光账本-自动-20261216-2140.json` / `拾光账本-手动-20261205-0841.json`；列表只认这个格式（正则），文件夹里用户自己的别的文件不碰。同一分钟重复备份会先删同名文件再写。
- **保留份数**：只清最旧的**自动**备份，手动备份不自动删；删除后同步清掉笔数缓存。
- **立即备份**：不受自动备份开关影响；备份中按钮变「正在备份…」，完成 toast「已备份 · 1,284 笔」并刷新列表。
- **恢复**：读文件 → `repo.importBackupJson()`，合并 + 按笔去重，不删现有账单；弹窗写明合并口径，完成后提示「已恢复 1,271 笔，新增 12 笔，跳过 1,259 笔重复」。删除单份备份走 `ConfirmDialog` 二次确认。
- **笔数缓存**：文件名不带笔数，`BackupPrefs.recordCounts` 缓存「文件名 → 笔数」（写入时记下），缓存没有的（比如用户从别处拷进来的备份）列表刷新时读文件补算并回写。
- **空状态**：还没有备份时显示「还没有备份 · 点上面的立即备份，或开启自动备份」。

**新增 / 改动文件**

- 新增：`data/prefs/BackupPrefs.kt`、`data/io/BackupStore.kt`、`data/io/BackupManager.kt`、`ui/page/backup/BackupViewModel.kt`、`ui/page/backup/BackupScreen.kt`
- 改动：`LedgerApp`（持有 `BackupManager`）、`MainActivity`（`onResume` 自动备份检查）、`MineScreen`（备份入口与状态文案）、`LedgerRoot`（`backup` 路由）、`app/build.gradle.kts`（版本 2.1.0 / versionCode 16）
- 原型：`prototype/backup.html`、`prototype/backup.png`
- 实机截图：`docs/screenshots/backup.png`（连同首页 / 账单 / 统计 / 日历 / 我的 / 设置一并放进了 README 的「界面」一节）

**验证**（模拟器 x86_64 实测）：进入页面显示空状态与「未开启」；点「立即备份」先弹文件夹选择器，选 `Documents/拾光账本备份` 并允许访问后写入 `拾光账本-手动-20261219-2329.json`，toast「已备份 · 4 笔」，统计条、记录列表刷新；开自动备份后频率可选、下次日期按「开启时间 + 间隔」计算，切「每天」后变 12 月 20 日（周日）；关掉开关后频率置灰、文案变「关闭中 · 只能手动备份」，「我的」入口变「上次 刚刚 ›」；把模拟器时间拨后一天回到前台，toast「已自动备份 · 4 笔」并多出 `自动` 文件，列表自动刷新；保留份数设 3 后再攒自动备份，最旧的自动份被删、手动份保留；恢复弹窗点「合并恢复」toast「已恢复 3 笔，新增 1 笔，跳过 2 笔重复，新建 1 个分类」；删除单份备份二次确认后文件消失、回到空状态；同步页签占位与「← 先用本地备份」正常。release 包 `shiguang-v2.1.0-release.apk`（33MB，arm64-v8a + armeabi-v7a，versionCode 16）构建通过。

## 单笔消费排行（2.2.0）

统计页在「分类排行」下面、「消费洞察」上面新增一块 **单笔消费排行**：把当月支出按单笔金额从高到低排，取前 10 笔。

- **数据**：`StatsViewModel` 直接复用当月 `observeBetween(monthFrom, monthTo)` 的流水，过滤 `type = 支出` 后按 `amountCents` 降序、同额按 `occurredAt` 降序取前 10；不新增数据库查询，记账 / 删记录 / 切账本跟着现有 flow 自动重排。
- **汇总条**：卡片顶部虚线框「前 10 笔合计 X ｜ 占本月支出 N%」，分母跟圆环中间的当月支出同一个数；当月不足 10 笔时改成「全部 N 笔合计」，卡片底部补一句「本月只有 N 笔支出，有几笔排几笔」。
- **每行**：名次圆标（1 珊瑚 / 2 奶油黄 / 3 薄荷渐变白字，4–10 米色素标）+ 标题（沿用 `recordTitle`：商户 > 备注 > 分类名）+ 副行「emoji 分类 · MM-dd」+ 右侧金额；第 1 名整行浅珊瑚底 +「最大」小签，其余行之间画虚线（第 1 名下面不画）。
- **标题右侧**：沿用 `SectionTitle`，写「共 N 笔」（当月支出总笔数）。
- **隐藏金额**：这一块的金额与合计显示 `****`，名次 / 标题 / 日期照常。统计页其余板块（圆环中心、分类排行等）暂未接隐藏金额，仍是原行为。
- **空状态**：当月没有支出时沿用统计页整页的「这个月还没有支出」，这块不出现，不做单独空态。
- **只读**：点行不跳转（这版不做）。

**2.2.1 调整**

- **位置**：单笔消费排行挪到「分类排行」上面（现在顺序：圆环 → 近 7 天 → 单笔消费排行 → 分类排行 → 消费洞察）。
- **前三名底色**：第 1 / 2 / 3 名整行都加浅色底，跟名次圆标同色系（珊瑚 `#FFF1EE` / 奶油黄 `#FFF5E3` / 薄荷 `#EAF6F2`）；卡片横向内边距改为 0 由行自己控制，色块从 6dp 起铺、文字仍从 11dp 起，比普通行宽 5dp，前三名之间留 3dp 缝。
- **近 7 天支出**：改成折线图（`Components.kt` 新增 `LineChart`，直线段 + 每个点小圆点 + 今天空心高亮，不再用平滑曲线和渐变填充）；横坐标从「前 6 天 / 今天」改成具体日期 `MM-dd`（`StatsUiState.weekDates`，最早 → 今天 7 个，今天加粗）。

**新增 / 改动文件**

- 改动：`ui/page/stats/StatsViewModel.kt`（`topRecords` / `expenseCount` / `topSum` / `topSharePercent` / `weekDates`）、`ui/page/stats/StatsScreen.kt`（板块 + `TopSpendCard` / `TopSpendRow` / `RankBadge` / 虚线圆角边框 / 折线图与日期轴）、`ui/component/Components.kt`（新增 `LineChart`）、`app/build.gradle.kts`（2.2.1 / versionCode 18）、`docs/screenshots/stats.png`
- 原型：`prototype/stats-rank.html`、`prototype/stats-rank.png`（2.2.0 原型；2.2.1 的调整以上表为准）

**验证**（模拟器 x86_64 实测）：38 笔支出 + 1 笔工资的演示数据下，榜单从 1,600.00 房租、499.00 京东、388.00 赣菜馆一路排到第 10 名 78.00 菜市场，汇总「前 10 笔合计 3,673.10 ｜ 占本月支出 81%」，收入不进榜；前三名色块宽于普通行且同色系；近 7 天折线图横坐标显示 12-19 至 12-25，今天加粗；开隐藏金额后金额与合计变 `****`；把数据改成 3 笔后汇总变「全部 3 笔合计」并出现底部提示；release 包 `shiguang-v2.2.1-release.apk`（33MB，versionCode 18）构建通过。

**2.2.2 调整**

- **折线图标金额**：近 7 天每个点正上方标当天支出，8sp 小字（今天用珊瑚色加粗，其余墨色），整数不带小数、非整数最多两位并去末尾 0（`78` / `50.5` / `52.9`）。
- **对齐**：`LineChart` 点位改为等宽槽居中排布（`slotW = width / 7`，点在第 i 槽中心），横坐标日期行同步改成 7 等分居中，金额、圆点、日期上下对齐；图表高度 66dp → 80dp，顶部留 16dp 给金额标签。
- **隐藏金额**：开了隐藏金额时 7 个标签显示 `****`。
- 改动：`ui/component/Components.kt`（`LineChart` 新增 `labels` / `labelColor` / `highlightLabelColor`，用 `TextMeasurer` 画文字）、`ui/page/stats/StatsScreen.kt`（`weekLabel`、日期行等分居中、图高 80dp）、`app/build.gradle.kts`（2.2.2 / versionCode 19）、`docs/screenshots/stats.png`。

**验证**（模拟器 x86_64 实测）：演示数据下 7 个点依次标出 78、26、50.5、42、26、65、52.9，与下方 12-19 至 12-25 一一对齐，今天标签珊瑚色加粗；release 包 `shiguang-v2.2.2-release.apk`（33MB，versionCode 19）构建通过。

## 统计页改版（2.3.0）

- **去掉顶部圆环**：圆环 + 图例整块删掉（分类排行已经能看出各类大致比重，重复了）；`DonutChart` 组件保留在 `Components.kt`，只是统计页不再引用。
- **新增「最近 6 个月支出」**：放在「分类排行」上面、「单笔消费排行」下面；形式跟分类排行一致——左侧月份标签（`7月` … `12月`）+ 中间 `SlimBar` + 右侧金额，按 6 个月里的最大值算比例，本月柱子用珊瑚色、历史月份淡珊瑚，本月标签加粗；标题右侧写「月均 X」。
- **数据**：`RecordDao` 新增 `MonthTotal` 与 `observeMonthlyExpense`（`strftime('%Y-%m', occurredAt/1000, 'unixepoch', 'localtime')` 按月分组求支出），`LedgerRepository` 透传；`StatsViewModel` 取「本月往前推 5 个月初 → 下个月初」的区间并补齐没支出的月份为 0，`StatsUiState` 加 `months` / `monthNames` / `sixMonthAvg`。
- **隐藏金额**：本块金额与「月均」显示 `****`（分类排行仍未接）。
- **现在统计页顺序**：近 7 天 → 单笔消费排行 → 最近 6 个月支出 → 分类排行 → 消费洞察 → 本月 vs 上月。
- 改动：`data/dao/RecordDao.kt`、`data/repo/LedgerRepository.kt`、`ui/page/stats/StatsViewModel.kt`、`ui/page/stats/StatsScreen.kt`、`app/build.gradle.kts`（2.3.0 / versionCode 20）、`docs/screenshots/stats.png`。

**验证**（模拟器 x86_64 实测）：补了 7–11 月各一笔房租 + 一笔吃饭后，6 行依次显示 7月 3,180.50、8月 2,740.00、9月 3,950.80、10月 3,320.60、11月 4,120.30、12月 4,524.40，月均 3,639.43，本月柱满格珊瑚色，柱子左端与分类排行对齐；开隐藏金额后 6 行金额与「月均」变 `****`；release 包 `shiguang-v2.3.0-release.apk`（33MB，versionCode 20）构建通过。

## 多模型厂商接入（2.4.0）

AI 识别从「只接 DeepSeek」扩成多厂商可选，默认仍是 DeepSeek；识别链路、测试连接、余额查询都跟着所选厂商走。

| 厂商 | 默认接口地址 | 默认模型 / 候选 | 余额查询 |
|---|---|---|---|
| DeepSeek（默认） | `https://api.deepseek.com` | `deepseek-flash`（支持识图）/ `deepseek-v4-pro` | `GET /user/balance` ✓ |
| 通义千问（阿里云百炼） | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen3.8-flash` / `qwen3-vl-plus` / `qwen4-max` | 无公开接口 |
| Kimi（月之暗面） | `https://api.moonshot.cn/v1` | `kimi-k2.6` / `kimi-k3` / `kimi-k3.1-pro` | `GET /users/me/balance` ✓ |
| 智谱 GLM | `https://open.bigmodel.cn/api/paas/v4` | `glm-4.6v-flash`（免费+识图）/ `glm-4.6v` / `glm-5.4` | 无公开接口 |
| 硅基流动 | `https://api.siliconflow.cn/v1` | `deepseek-ai/DeepSeek-V4.1-Flash` / `Qwen/Qwen3.8-27B` | `GET /user/info` ✓ |
| 自定义 | 手填 | 手填 | 按 DeepSeek 格式尝试 |

- **厂商目录**：`ocr/AiProvider.kt` 的 `AiProvider` + `AiProviders`（id / 名称 / 默认地址 / 默认模型 / 候选模型 / 余额类型 / Key 提示 / 识图提示）；选厂商只是带出默认地址和模型，三个字段仍可手改。
- **配置存储**：`QuickPrefs` 新增 `ai_provider`（默认 `deepseek`）；老配置没存过厂商时按接口地址自动认（dashscope / moonshot / bigmodel / siliconflow）。`setAiProvider` 换厂商时同时写入该厂商的默认地址和模型（自定义则清空）。识别入口 `ScreenAnalyzer` 把 `provider` 一并塞进 `LlmClient.Cfg`。
- **测试连接**：仍发一次最小对话；第一次带 `temperature=0` + `response_format=json_object`，若厂商返回 400/422 自动去掉这两个字段重试一次（Kimi / GLM 等对参数更挑剔的模型也能过）；401/404/超时直接报错不重试。
- **余额查询**：`LlmClient.balance` 按 `BalanceKind` 分发并解析各家结构——DeepSeek `balance_infos[]`、Kimi `data.available_balance / voucher_balance / cash_balance`、硅基流动 `code=20000 + data.totalBalance / chargeBalance / balance`（`.com` 国际站显示 USD、`.cn` 显示 CNY）；通义千问 / 智谱没有公开余额接口，余额块直接显示「没有公开的余额查询接口，请到官网控制台查看」，不出查询按钮。错误信息兼容 OpenAI 风格 `error.message` 和硅基流动的顶层 `message`。
- **界面**：AI 识别卡片里「模型厂商」6 个圆角片（3×2 排），下方「模型」带该厂商候选模型小片 + 识图提示；API Key 占位符跟着厂商变；换厂商时清掉手动输入直接显示新默认值，旧余额清空。

**验证**（模拟器 x86_64 实测，本机 `10.0.2.2:8765` 起 mock 接口）：自定义厂商填 mock 地址 → 测试连接先带 `response_format` 被 400 拒掉、自动去掉后重试 200 成功；余额按 DeepSeek 结构显示 ¥110.00（充值 100.00 · 赠送 10.00）。Kimi 切过去地址/模型自动变 `api.moonshot.cn/v1` + `kimi-k2.6`，改地址到 mock 后查 `/v1/users/me/balance` 显示 ¥23.46（充值 20.46 · 赠送 3.00）。硅基流动查 `/v1/user/info` 显示 ¥88.88（充值 88.00 · 赠送 0.88）。通义千问余额块显示无公开接口、无按钮。DeepSeek 填假 Key 查真实接口 → 卡片显示「查询失败：接口返回 401，Authentication Fails…」；恢复 DeepSeek 默认并清空测试 Key。release 包 `shiguang-v2.4.0-release.apk`（33MB，versionCode 21）构建通过。

## 下一站

原计划的自动记账（通知/短信/无障碍三条采集通道 + 待确认队列）往后放，等一键记账在真机上跑一段时间、拿到识别率再说。
真正值得先补的：预算、月度总结、应用锁、云同步。
（账户管理、分类管理已在 1.8.0 补齐；多账本和 Room 真实迁移已在 1.10.0 补齐；设置页在 2.0.0 补齐；备份在 2.1.0 补齐；单笔消费排行在 2.2.0 补齐、2.2.1 调位置和样式、2.2.2 折线图标金额；2.3.0 去掉圆环、加最近 6 个月支出；2.4.0 接入多模型厂商。）

## 许可

本项目采用 MIT License，详见 [LICENSE](LICENSE)。
