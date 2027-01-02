# AE2 Pattern Disk 架构手册

给接手这套代码的人：这页讲**代码怎么组织、东西放在哪、改哪里**。

玩法说明在 `PLATFORM.md`（英文，商店页用；MCMOD 版在 `PLATFORM_MCMOD.md`），API 用法在 `../README.md`，未完成与已知欠账在 `TODO.md`，待发改动在 `../CHANGELOG_UNRELEASED.md`、已发布留档在 `../CHANGELOG.md`，发版流程与踩坑在 `RELEASE.md`，本地依赖怎么凑齐在 `LOCAL_DEPS.md`。本手册不重复它们。

（本目录 `docs/` 只放文档：本手册、平台说明两份、待办及其编写规则 `TODO_STYLE.md`、上游 API 请求、发版手册 `RELEASE.md`、编码模式注册规范 `ENCODING_MODES.md`、更新日志编写规则 `CHANGELOG_STYLE.md`、资产授权清单 `ASSET_LICENSES.md`，以及两份**本机本地**信息——`LOCAL_DEPS.md`（路径索引）与 `LOCAL_CLONES.md`（上游镜像基线），后两份已列入 `.gitignore`，不随仓库分发。仓库根只留 `README.md`、`CHANGELOG.md`、`CHANGELOG_UNRELEASED.md` 这三个按惯例必须在根的文件，外加给 AI 代理的入口 `AGENTS.md`。）

版本基线：NeoForge 21.1.268 / MC 1.21.1 / AE2 19.2.20 / Java 21（2026-12-21 开发基线由 21.1.241 升到 21.1.268，`mods.toml` 声明地板仍为 `[21.1.241,21.2.0)`）。取数口径是 `gradle/libs.versions.toml` 的 `ae2`（`build.gradle` 走 `libs.ae2`）；`gradle.properties` 里的 `ae2_version` 是未使用的历史键，不要把它当真相。

三条工程约束：

- **只用 AE2 公共 API**：不反射内部类当 API，也不 mixin AE2 核心。现存两处例外：客户端 `KeySortersMixin`（`@Mixin(targets = "appeng.client.gui.me.common.KeySorters")`，把终端「按 mod」排序的组内顺序换成数值序，`require = 0` + `required: false`，AE2 改签名时只是静默失效；见 §7）；服务端 `CraftingCpuLogicBatchMixin` 及其三个访问器混入（只在 `executeCrafting` 的 HEAD 尝试整批交接，返回 0 时原版方法照常执行，用于把 CPU 库存整批交给批处理装配室；外来 CPU 注入按 `CpuBatchGuards` 自动回退；同样 `require = 0` + `required: false`）。新增例外必须有明确理由，并记进 `UPSTREAM_API_REQUESTS.md`（属上游行为时）或该例外旁的代码注释。
- **美术资源归本项目**：机器资源统一放 `assets/ae2_pattern_disk/textures/`，不直接引用 `ae2:` 纹理。借用的复制件清单与授权分档见 `docs/ASSET_LICENSES.md`；零件/物品显示模型仍继承 `ae2:item/display_base`、`ae2:part/display_off`、`ae2:item/cable_interface`，这算模型继承而不是贴图借用。

---

## 1. 源集与包地图

### 源集

| 源集 | 位置 | 说明 |
|---|---|---|
| `main` | `src/main/java` | 公共与服务端。方块、方块实体、菜单、API |
| `client` | `src/client/java` | 只在客户端加载。`build.gradle` 刻意把它与 main 分开，让公共代码无法误引客户端类——这不是洁癖，是编译期防线 |
| `main/templates` | `src/main/templates` | `neoforge.mods.toml` 模板，构建期展开 |
| `generated` | `src/generated/resources` | 数据生成的输出目录（`build.gradle` 已把 `--output` 指向它并接进 main 资源）。当前为空——没跑过 datagen |
| `test` | `src/test/java` | 元件表快照、差量包与占用统计缓存的 JUnit 回归测试，以及磁盘宿主的契约测试（终端样板栏的覆写锚点、存档键字面量）；GameTest（供应器、谐振、欠账守卫、CPU 整批混入是否挂上）用 `./gradlew runGameTestServer -PnoNeoEcoPrototype` 跑（原型件的类在 GameTest 服务端缺失）；界面交互与时序另需实机验证 |

模块信息写在 `src/main/templates/META-INF/neoforge.mods.toml`，不要直接改构建产物。

### 包地图

| 包 | 文件数 | 职责 |
|---|---:|---|
| （根包） | 3 | 模组入口 `AE2PatternDisk`、注册表 `AEPatternRegistries`、AECS 在场才注册的 `MeteoritePatternProviderRegistrations` |
| `api` | 18 | **对外稳定面**。给"搬运磁盘"与"供应样板"的第三方模组用，包路径与签名改动等于破坏兼容 |
| `common` | 1 | capability 注册入口 `AEPatternDiskCapabilities` |
| `common/logic` | 37 | 纯逻辑。不依赖菜单、屏幕、网络，可在服务端线程之外读懂 |
| `common/menu` | 4 | 这一层只剩共用骨架：`AbstractPatternDiskTermMenu`、`IPatternDiskTerminalHost`、`ClientActionPayload`、转存器菜单 |
| `common/menu/cell` | 22 | 元件管理终端全套：菜单、搬运、编码槽编辑、两个管理域、驱动器扫描与用量、分区/升级库存 |
| `common/menu/pattern` | 21 | 样板编码终端、管理终端、三个供应器菜单，以及编码状态机与磁盘索引 |
| `common/menu/assembler` | 3 | 两个装配室的菜单 |
| `common/menu/slot` | 3 | 终端里的几个特殊槽（样板输出、空白样板、存储元件） |
| `common/block` | 6 | 方块类 |
| `common/block/entity` | 18 | 方块实体（含两个带磁盘供应器的抽象基类） |
| `common/part` | 7 | 线缆面板形态的部件（含面板基类） |
| `common/pattern` | 6 | 磁盘内容的数据结构、库存适配、容量档、内容版本快照 |
| `common/item` | 2 | 磁盘物品与升级卡包装 |
| `common/recipe` | 1 | 洗掉磁盘标记的合成 `ClearDiskMarkRecipe`（见游戏内指南的 pattern disk 页） |
| `common/util` | 2 | NBT 与掉落物小工具 |
| `network` | 10 | 数据包（客户端与服务端各半） |
| `integration/…` | 59 | 邻居模组适配，一个包一个邻居（15 个子包 + `package-info`） |
| `config` | 3 | 模组配置 |
| `client`（客户端源集根） | 2 | 客户端入口 `AE2PatternDiskClient`、物品显示属性 `InitPatternDiskProperties` |
| `client/gui` | 46 | 屏幕、面板、按钮、表格模型 |
| `client/integration` | 34 | JEI / EMI / IPN / JECH 与各邻居的客户端侧适配 |
| `client/sort` | 4 | 排序口径（数值序、阶层表、名字门槛） |
| `client/render` | 2 | 高效分子装配室的 BEISR 与驱动器高亮 |
| `mixin` | 5 | 服务端 4 个 CPU 整批交接混入（主源集）与客户端 `KeySortersMixin`（客户端源集），见 §7 |

主源集 230 个 `.java`，客户端源集 89 个。

### 分层规矩

- `api` 只放第三方会写的类型（接口、数据对象、门面）。它不反向依赖 `common/menu` 或屏幕。
- `common/logic` 里放"能单独读懂、能单独讲清"的东西：`CellBuffer`、`SmoothReturnQueue`、`PatternPlanCache`、`BatchSynthesisEngine`、`BatchLane`、`ProductDelivery`、`TransfererOperations`、`AssemblerOutputResolver`、`DiskSlotVersions`。回调优先——构造参数接 `Supplier` / `Runnable`，不主动抓菜单服务。确实需要宿主时可以直接收 BE 类型（`TransfererOperations` 收 `PatternTransfererBlockEntity`，`PatternDiskProviderLogic` 收 MC `BlockEntity`），该不该留在 logic 按 §9 那三个"不"判，不按"认不认识 BE"判。当前回归测试覆盖 `common/menu` 的元件表与统计缓存，本包的供应器阻挡、抽取节拍、磁盘契约、流体替代与 `BatchLane` 调度。
- `common/menu` 里放"必须知道菜单服务"的东西。判据很简单：一段代码要不要用 `getPlayer()`、`sendClientAction`、`notify*`、`sendPacketToClient`？要，就留在菜单。
- `integration/<邻居>` 只写那个邻居的适配，**邻居的类型不得漏进总是加载的类**（这才是红线，见 §6）。核心代码引用 `integration` 包自己写的门禁与契约类是允许的：现在是 11 个文件共 43 处 import，入口 `AE2PatternDisk` 占 15 处（7 个软依赖门禁 + 8 个门禁通过后才碰的注册/特性类），其余分散在 `AEPatternRegistries`（5）、`EncodingTermStateMenu`（6）、`PatternDiskEncodingTermMenu`（6）、`EncodingTierMenuState`（4）、`EncodeCellEditor`（2），以及 `PatternDiskProviderLogic` / `ProviderPushTargets` / `PatternEncodingLogic` / `PatternDiskProviderMenu` / `SelfAssemblingPatternDiskProviderLogic` 各 1 处。客户端侧 `client` 核心包对 `client/integration` 是 14 处 import。
- `common/menu` 与 `common/logic` 的归属按内容判、不按"能不能单独测"判：`DiskEncodingLogic`、`PatternEncodingLogic`、`DiskIndex`、`DiskMarkRules`、`ProcessingOutputMath` 都不碰菜单服务，看着像 logic，但它们读写的是菜单的 `@GuiSync` 项与宿主接口，留在 `common/menu` 是和协议同位置，不要搬。

### 文件规模与拆分深度

**基线来自 AE2 自己**（`D:\Temp\Applied-Energistics-2`，分支 `1.21.1`，`appeng/menu` 合计 11316 行）：

| AE2 的类 | 行数 | 性质 |
|---|---:|---|
| `AEBaseMenu` | 1032 | 框架基类，唯一的四位数 |
| `MEStorageMenu` | 750 | 存储终端基类 |
| `PatternEncodingTermMenu` | 704 | 具体终端（编码） |
| `PatternAccessTermMenu` | 499 | 具体终端（样板访问） |
| `appeng/parts/encoding/PatternEncodingLogic` | 316 | 编码状态机，被菜单持有 |

结论：**AE2 的具体终端没有超过 750 行的**。它把「状态 + 处理」压进一个 logic 对象（`PatternEncodingLogic`，
316 行），菜单只留 `@GuiSync` 字段、槽位与动作登记，而且动作直接绑到逻辑对象上：
`registerClientAction(ACTION_SET_MODE, EncodingMode.class, encodingLogic::setMode)`。菜单不是中转站。

据此定两条规矩：

1. **一个类只装一件能一句话讲清的事；>800 行必须拆，具体菜单目标 ≤650 行。**
2. **拆的是「状态 + 它的不变量」，不是方法分组。** 只有方法搬走、状态还留在菜单的拆法（叫它门面拆分）
   会把菜单变成上下文对象：协作类反过来通过 `menu.xxx` 摸一堆成员，再为它们把 `private` 放宽到包内。
   行数散了，耦合没散。判据是：协作类的构造参数里，**菜单引用应当被快照、窄接口或回调取代**；
   如果它需要菜单上超过 5 个成员，说明这块的状态还没搬干净，先搬状态。

两种合格的拆法，按优先级：

- **状态先行**：把「谁拥有这份状态」整体搬到新类（如空白样板记账与两个样板槽合成一个 dock），菜单持有它并转调。
- **窄接口/快照**：确实需要菜单服务时，传一个 3–6 个方法的接口或一个 record 快照，不传整个菜单。
  样本：`pattern/DiskMarkBinder` 收 `Source(category, mode, chiseling)` 快照 + `DiskSlots` 回调（菜单传
  `this::writeDiskSlot`）与 `DiskIndex`，**对菜单零引用**。

包也按功能分区，不按「都是菜单」堆一层：`common/menu` 只留共用骨架，元件终端在 `common/menu/cell`，
样板终端与供应器在 `common/menu/pattern`，两个装配室在 `common/menu/assembler`。子包之间可以互相 import，
但**包内访问器不跨包**——需要跨包复用的东西提升成 public（如 `cell.CellHostSwap`），不要靠往同一个包里塞文件来省事。

`CellManagementTermMenu` 是按这两条规矩拆的样本：动作入口留在菜单，搬运 / 分区编辑 / 两个管理域 / 收藏夹 /
清单同步各一个类，菜单本体 653 行。

**`@GuiSync` 字段可以进父类，不能进协作对象。** AE2 的 `DataSynchronization#collectFields`
从运行时类出发，沿继承链逐层 `getDeclaredFields()`，直到 `AbstractContainerMenu` 为止
（`D:/Temp/Applied-Energistics-2`，分支 `1.21.1`，`appeng/menu/guisync/DataSynchronization.java:43-60`）。
所以同步字段搬进抽象父类照常被收集，搬进菜单持有的某个协作类则根本不在扫描范围内。编码终端据此把
雕凿 / 高级 / 过载三档的 19 个同步字段连同操作它们的状态机整体搬进 `pattern/EncodingTierMenuState`：
父类只 `extends AbstractPatternDiskTermMenu`，**不** `implements IPatternEncodingHost`；具体菜单实现该接口，
并继承父类给出的公开方法（因此父类里的 `advancedSidesByKey()` 不能写 `@Override`）。
父类另外只向菜单要两样东西：`dock()` 与 `chiselingInputSlot()` 两个构造期才建好的槽。中间那一层
`EncodingTermStateMenu` 再要 `getAndUpdateOutput()` 与 `refillBlankPatternSlot()`（依赖菜单里那份
`PatternEncodingLogic` 与编码槽）。两层父类都不 `implements IPatternEncodingHost`，由最下面的具体菜单
实现接口并继承公开方法。类层次：`AbstractPatternDiskTermMenu` → `EncodingTierMenuState`(769)
→ `EncodingTermStateMenu`(789) → `PatternDiskEncodingTermMenu`(793)。

2026-11-05 全仓清洗后，`src/` 下**没有 >800 行的 Java 文件**（当前最大 793）：

| 原文件 | 行数变化 | 拆出的同包类（行数） |
|---|---|---|
| `pattern/PatternDiskEncodingTermMenu` | 2148 → 793 | `EncodingTierMenuState` 769、`EncodingTermStateMenu` 789 |
| `logic/PatternDiskProviderLogic` | 2020 → 681 | `ProviderPendingBatches` 648、`ProviderPushTargets` 467、`ProviderExtraction` 423、`ProviderMirrorView` 148、`ProviderSettings` 139 |
| `block/entity/BatchAssemblerBlockEntity` | 1624 → 629 | `BatchLaneRunner` 715、`BatchOutputDelivery` 277、`BatchPersistence` 189、`BatchTuning` 176、`BatchHost` 62 |
| `client/gui/CellManagementTermScreen` | 1389 → 630 | `CellToolbar` 518、`CellTablePainter` 492 |
| `client/gui/PatternDiskEncodingTermScreen` | 1148 → 705 | `EncodingDiskListWidgets` 298、`EncodingTierWidgets` 297 |
| `client/gui/PatternDiskManagementTermScreen` | 1119 → 405 | `DiskTableWidgets` 740、`DiskToolbarWidgets` 243 |
| `block/entity/PatternDiskAssemblerBlockEntity` | 923 → 307 | `AssemblerCrafting` 538、`AssemblerGridLogistics` 319 |
| `pattern/PatternDiskManagementTermMenu` | 715 → 613 | `DiskClientView` 154、`DiskContentSync` 104 |

三个新类（793 / 789 / 769）仍高于「目标 ≤650」，后续按「状态先行」把编码流程整体搬进逻辑对象，
不要按行数硬切；`SourceSizeGuardTest` 钉住这三份不再变长，以及全仓 800 行硬线。本轮是纯重构，
`compileJava` / `compileClientJava` / `test` 全绿；
编码终端档位切换、标记与磁盘清单同步、三个屏幕的控件层级与拖放命中，已于 2026-11-05 经 `runClient`
实机验收通过。

**不要为了行数拆**：没有独立不变量、只是被调用几次的方法留在原地；拆到「贫血模型 + 一堆 getter」比不拆更糟。

---

## 2. 核心概念

### 2.1 样板磁盘

`common/item/PatternDiskItem.java`——容量档见 `common/pattern/PatternDiskTier.java`（1k→4、4k→16、16k→64、64k→256、256k→1024）。

内容存在物品组件里，读写入口是 `api/PatternDiskContents.java`（不可变值对象：`patterns()`、`capacity()`、`used()`）。**取出来的 `ItemStack` 元素是共享可变的**，谁在别处改它，谁就把所有持引用的人一起改了——需要快照时按 `.copy()` 取一份。

磁盘空着时是无类型的，第一张写进去的样板决定它的类型；`api/PatternClassifier.java` 负责把 AE2 样板归成一个稳定类型键。

### 2.2 磁盘标记

标记是 `AEPatternRegistries` 注册的那个字符串组件 `DISK_PREFIX`（注册名 `disk_prefix`，声明在 `AEPatternRegistries.java:297`），记的是"这张盘归哪台机器 / 哪类配方"。有两种写法，显示与搜索会把它们归一：

- 导入过配方：`#<配方类别>`，例如 `#minecraft:crafting`
- 手动编码：`#mode:<模式>`

规则集中在 `common/menu/DiskMarkRules.java`（模式 → 标记、标记 → 可读名前的清洗）；可读名与 tooltip 那一侧在 `client/gui/PatternDiskMarks.java`。

物品自身的 tooltip 那行由 `client/gui/PatternDiskMarkTooltip.java` 挂在客户端的 `ItemTooltipEvent` 上拼——可读名要靠 EMI/JEI 的配方类别名，写进 `PatternDiskItem.appendHoverText` 会让主源集反向依赖客户端源集。

**已知行为**：雕凿档有专属标记 `#rechiseled:chiseling`（雕凿页真实类别 id，由上传路径直给；旧盘上的 `#mode:chiseling` 仍兼容识别）；
而**高级档没有专属标记**，写盘时它盖的是「进入高级档之前那个常规档」的标记——这是已知行为，不是缺陷。

**但这里要分清两侧**（同一句话在两侧的结论相反，合写必然误导）：

- **写盘侧**（绑什么标记）：确实继承，承上述的已记录行为。
- **匹配侧**（选目标盘）：锚点是**样板类型**，不是标记字面量。标记是类型的另一种写法（{@code DiskMarkRules}
  负责互转），有标记就反查它代表哪类样板、没标记就用盘自己的类型锁。于是那句「继承来的标记」在高级/过载档下
  反查出来是**常规档**类型（如 {@code ae2:crafting_pattern}），而当前档编的是
  {@code advanced_ae:adv_processing_pattern}、两边不同，自然不匹配——不需要再写一条「某档不认标记」的特殊规则。
  细节与完整分层见 `ENCODING_MODES.md` §七。

### 2.3 宿主、上传落点、序列号

一台"支持磁盘的机器"实现 `api/IPatternDiskHost.java`（有磁盘槽的库存）。它对外交出的终端样板栏不是盘上的样板，而是一格恒空的上传落点（`common/logic/DiskHostSupport.UploadRow`，口径见 §4.2）：读不到、取不走任何虚拟样板，只接写。

跨模组还有一条路：`api/DiskHostCollector.java` 让别的模组把自家宿主交给本模组的编码终端，注册口是 `PatternDiskApi.registerDiskHost`，存储实现 `api/PatternDiskHostRegistry.java`。

`api/IPatternDiskUploadTarget` 是那格落点对外露出的写入口：`upload` 把样板落到宿主背后的第一张收得下的盘（规则与 `PatternDiskApi.insert` 同一套，空白样板照扣或抵债），`isDiskRow` 报这一行是不是落点。门面里只有 `PatternDiskApi.uploadTarget` 一个换出口，`null` 就是「这份终端栏背后没有盘」。PR #7 的三条接口（`supportsTerminalUpload` / `isTerminalDiskRow` / `uploadToTerminalDisks`）都建在这一个出口上。

`api/NetworkBlankPatternSink.java`（工厂 `PatternDiskApi.blankPatternSink`）是记账那一侧：自建宿主与外部适配都拿它把空白样板扣在 / 退回到宿主所在的网络。

**序列号（serial）**是终端与机器之间的通用货币：客户端只认序号，不认槽位。`common/menu/DiskIndex.java` 负责"网格里的磁盘槽 ↔ 稳定序列号"这层映射，`common/pattern/DiskSlotVersions.java` 记内容版本快照，用来回答"自上次看过之后变没变"。

### 2.4 空白样板记账

往磁盘里写一张样板，欠网络一张空白样板。`api/BlankPatternSink.java` 是网络那一侧的契约（扣取与退还），终端在取盘/回流时与它对账。终端自己那一格空白样板是真存货（`common/menu/slot/BlankPatternSlot.java`，上限 `CAPACITY = 4` 张）：菜单每 tick 从网络补齐差额，编码与从磁盘取样板都先扣它、槽空了才向网络要；退还的空白样板也先进这一格，满了才溢出到网络。网络那侧的补料与回退都走 `StorageHelper.poweredExtraction`，与 AE2 终端取物同一道能耗口径。

**退还按「真的取走了几份」记账**，不按「打算清掉什么」：`PatternDock#takeEncoded()` 清空编码槽后回读那一格，只有回读为空才算清空发生了（槽被禁用、被别处改回、调用方拿着旧快照时，`AppEngSlot#set` 会静默不写）。少这一道复核，写盘与上传两条路每点一次就能刷出一张凭空多出来的空白样板。

**欠账（2026-12）**：网络里连一张空白样板都拿不出时，取走不再被拒绝，而是把这一张记成**盘上的一笔债**
（`PatternDiskContents#debt`，跟着盘走，盘销毁即销账）。债只占这张盘的上限：`effectiveCapacity() = max(0, capacity - debt)`，
一张债一格，欠满就是 0 格。不留下限，因为垫出去的空白本来就是 ME 网络的：欠满时这张盘暂时写不进，等所在机器
从网络补扣把债还掉，上限自己涨回来——不需要靠"留一格还能写"给玩家留台阶。结清有两条：

- 写盘时省下的那张空白优先抵债（`PatternDiskApi#writeAndCharge` 里，抵债不生成物品、也不占网络存储）；
- 盘所在的机器每秒从网络补扣一张，规则只有一份（`DiskHostSupport#settleDebt(InternalInventory, BlankPatternSink)`），
  每个持盘宿主在自己的 tick 上调一次：方块形态在供应器方块实体的 `serverTick`，面板形态在
  `AbstractDiskPatternProviderPart#pumpLogic`（部件没有方块实体 tick），闪电科技的过载与封包（含无线）在
  注册时改绑的静态 ticker 上，批处理装配室在自己的网格 tick 上。**新加一个持盘宿主就必须给它接一条**，
  漏掉的宿主里债永远还不清、上限一直缩水，而容器又锁着盘。

取走本身的闸口在自建终端里（见 §4.2）：网络与终端槽都拿不出空白样板时直接拒绝，欠账只在"闸口说拿得出、真扣的时候没了"这种竞态下兜底。
公开的 `PatternDiskApi#removeAt` 同样按"取走"记账（API 14）：删除不付账就记债，堵住"读副本 + 删盘上那条"的白嫖路径。

兜底的三道锁，缺一不可：

- 磁盘栏（`DiskHostSupport.GuardedDiskInventory`）整栏不取不放；
- 破坏守卫（`DebitedDiskGuard`）：左键、扳手、爆炸三条路都查，**并且对外挂部件遍历六面 + 中心**——
  只查"被点的那一面"时，挖走承载面板的线缆或炸掉它会连带部件一起掉落，盘上的债就跟着走了；
- 批处理装配室的盘槽（`BatchAssemblerBlockEntity.DiskInventory`）不收也不放欠债的盘：那台机器不是
  `DiskHostSupport` 的宿主，补扣由它自己在 `tickingRequest` 里按秒调，锁是第二道。

---

## 3. 设备逐个说

### 3.1 ME 样板磁盘供应器

方块 `common/block/PatternDiskProviderBlock.java` + 方块实体 `PatternDiskProviderBlockEntity` + 面板 `common/part/PatternDiskProviderPart.java`。两形态共享宿主契约 `PatternDiskProviderHost` 与一份逻辑 `common/logic/PatternDiskProviderLogic.java`——出样板、收回产物那条路只写了一遍。

**磁盘那半（2026-10 收敛）**：四台带磁盘的供应器（方块/面板 × 普通/自装配）原来各抄一份「磁盘栏 + 终端视图 + 重建 + 掉落顺序 + 内存卡剥离」，逐行重合接近一半，改一条语义要动三到四处（镜像只读那次修复就是那么改的）。现在只剩三层：`common/logic/DiskHostSupport.java`（磁盘栏与它的 NBT、空白样板的网络记账、重建、掉落前的镜像清理、内存卡拆样板段、磁盘变更通知）、`AbstractDiskPatternProviderBlockEntity`（93 行，AE2 那几个覆盖点的转接）、`AbstractDiskPatternProviderPart`（205 行，面板独有：推入方向、碰撞箱与连接长度、红石转发、部件生命周期、菜单入口）。四个具体宿主合计 121 行，各自只剩注册物品、逻辑类型与模型常量（行数口径：去注释、去 import、去 package、去空行）。批处理装配室不走这一层：它没有镜像样板栏，样板来自自己的配方池，对外也返回空栏。

**镜像样板栏对外只读**：`PatternDiskProviderLogic#getPatternInv()` 返回只读视图（读给副本、写与取全拒、拒绝日志 5 秒冷却），镜像原件留在类内只供重建与清空。原因是第三方上传器可以绕过 `getTerminalPatternInventory()` 直接写镜像（ExtendedAE Plus 按类名子串匹配到自装配供应器后就是这么写的），而镜像里的样板没有任何磁盘背书：网络看得见、磁盘里没有、拆机不掉。

这处覆写删掉不会编译失败，只会静默退回原件。所以四个 Logic（本模组一个 + 三个集成各一份）都在**自己**构造器末尾调 `PatternsFromDisks.verifyMirrorIsReadOnly` 自证一次，只读视图没生效就当场炸。校验不能放基类构造：那时子类字段还没初始化，`getPatternInv()` 必然还是原件，等于误报。判据方向由 `MirrorReadOnlyGuardTest` 钉住；「四个构造器都调了」这条只能靠审读——真 new 一个 Logic 要 MC 注册表，纯 JUnit 起不来，NeoForge 的 `Bootstrap` 又要 FML 的 mod 加载表，只有实机启动拿得到。

**自装配变体**：`MeteoritePatternProviderBlockEntity` 配 `SelfAssemblingPatternDiskProviderLogic`（378 行），能在供应器内部直接做完的合成不往外推。它整套注册在 `MeteoritePatternProviderRegistrations.java` 里，条件是 AE2 Crystal Science 在场（软依赖入口 `integration/ae2cs/AecsSoftDep.java`）。面板形态 `common/part/MeteoritePatternProviderPart.java` 共用同一份宿主契约与逻辑，自己只多一件事：自装配产物的回送由服务端的世界 tick 事件驱动（部件没有方块实体那种每 tick 回调，而网格的 `IGridTickable` 服务槽归 AE2 的供应器逻辑），贴附面顶替「推入方向」里的方位参照也已收进面板基类。

### 3.2 样板转存器

`PatternTransfererBlockEntity` 留了生命周期、库存与 NBT、方向/子模式、输出配置与菜单入口；模式枚举在 `common/pattern/TransferDirection.java` 与 `common/pattern/TransferMode.java`。槽位准入与切换模式后的物品迁移在 `common/logic/TransferSlotRules.java`（菜单槽位与对外物品处理器共用同一套 `mayPlace`）；搬运（倒出样板、复制磁盘、转存编码样板或样板磁盘里的配方、导入模式的同类型磁盘/ME 存储抽取，以及倒出方向按输出配置把右侧输出槽产物自动弹到相邻容器）在 `common/logic/TransfererOperations.java`；对外物品处理器在 `common/logic/TransfererItemHandler.java`，六面全部暴露，输出配置不限制对外 IO。

### 3.3 高效分子装配室

`PatternDiskAssemblerBlockEntity`（911 行）跑 8 个并发执行单元。一个单元是 `common/block/entity/CraftUnit.java`：3×3 网格 + 输出槽 + 进度。产物往哪走、送不掉怎么记账在 `common/logic/ProductDelivery.java`。速度按 `SPEED_STEPS`、电费按 `SPEED_TAXES` 两表取档，两表同下标、与扩展分子装配室（EAE）同档：空卡每 tick 推进 20 点进度、五卡 100 点，每点进度付 1.0~5.0 AE；进度取的是 `extractAEPower` 实际提到的那部分除以税率，电不够就按比例少走，不是「有电就免费跑」。

### 3.4 批处理装配室

全项目最复杂的一台。`common/block/entity/BatchAssemblerBlockEntity.java` 是编排者，真正的重活拆在 `common/logic`：

| 类 | 干什么 |
|---|---|
| `BatchSynthesisEngine` | 一条作业怎么兑现成产物：摊销块与单件慢路径 |
| `BatchLane` | 一个样板的下单线程：自己的队列、静默窗口、分批分类与批龄上限 |
| `BatchPatternAnalyser` | 分析新入队样板的线程池（速度卡定尺寸，1 << 卡数，上限 16）与失败上报 |
| `BatchRecipePool` | 九张盘上的样板汇总成一份对 CPU 可见的池子 |
| `PatternPlan` / `PatternPlanCache` | 把样板解析成执行计划并缓存 |
| `CellBuffer` | 机器私有的元件缓冲：材料与产出都从这里中转，不直接进网络 |
| `CellSlotSettings` / `BatchRequestSource` | 每个元件槽的优先级与请求来源三态筛选（复用 `CpuSelectionMode`） |
| `SmoothReturnQueue` | 产物摊到若干 tick 交出去，不一次砸进网络 |
| `ParallelSlotProbe` | "这次交付能装下几份完整配方" |
| `BatchWorkState` | 对外报告的工作状态（12 档） |

速度卡同时决定两件事：分析线程池大小，以及机器一次能承纳的样板下单线程数（都是 `1 << 卡数`，四张卡 16 条）。元件与网络都不是线程安全的，所有实际访问仍留在服务端 tick 线程，线程数限制的是同时在队列里的样板数，不是并行写元件。调度层按样板拆成独立下单线程：每个样板有自己的 `BatchLane`、自己的静默窗口、分批分类与批龄上限，一条样板的到货只拨回它自己的时钟；新样板在名额满时被拒收（`availableParallelSlotsFor` 也答 0），已在队列里的样板照常收料。窗口口径（整窗、短窗、整窗探针、久停复位）与批龄上限都在 `BatchLane` 里，可以单独检验；`BatchLaneRunner` 负责准入（`canAdmit` / `routeArrival`）、给本轮就绪线程均分操作预算（`runThreads`）与逐条线程执行（`runLane`）。

### 3.5 编码终端与管理终端

编码终端 = 菜单 `PatternDiskEncodingTermMenu` + 屏幕 `client/gui/PatternDiskEncodingTermScreen.java`。菜单里塞了四套常规编码模式、磁盘列表协议、写盘/取盘、标记与命名。屏幕侧有 4 个常规档面板（`CraftingEncodingPanel` / `ProcessingEncodingPanel` / `SmithingTableEncodingPanel` / `StonecuttingEncodingPanel`）、磁盘列表面板 `DiskListPanel`，以及雕凿这一额外档（`ChiselingEncodingPanel`）——额外档的图标、可用性、互斥与可见性由屏幕里一张注册表 `List<ExtraTier>` 统一派生，加档流程见 `ENCODING_MODES.md`。高级 / 过载 / 谐振是处理模式的三种变体，由右侧常驻模式子按钮 `EncodingModePanel` 直接选择，行表 `ProcessingVariantPanel` 与编辑区共享同一份输入输出；衍生窗口顶部横排处理四变体页签，高级方向以行内当前方向一览 + 底部抽屉细编辑。

管理终端继承编码终端的两侧（菜单加 `PatternDiskManagementTermMenu`，屏幕加 `PatternDiskManagementTermScreen`），多出来的是"按机器分组的整表"：行模型 `DiskTableRowBuilder` / `DiskTableRowModel`，盘内样板的搜索与排序 `DiskPatternView`，粘贴过滤 `DiskEntryFilter`。

### 3.6 无线终端

两个无线终端共用 `WirelessPatternDiskTerminalItem`，差的是菜单类型。登记全在 `integration/ae2wtlib/WirelessTerminalRegistrations.java`。

---

## 4. 关键数据流

### 4.1 写一张样板进磁盘

1. 屏幕发客户端动作（名字即协议，见 §5）。名字前缀与磁盘序号一起走 `sendClientAction`。
2. 服务端在菜单里校验：目标盘还在不在（`DiskIndex.refOf`）、容量、类型锁、前方有没有空白样板欠账。
3. 写成功后向客户端回执（聊天栏或终端提示），并触发磁盘清单刷新。
4. 自动落盘目标由屏幕在"过滤完之后"算出来（`setClientAutoDisks`），早一帧算就可能指到此刻已经看不见的盘上。

### 4.2 取一张样板出磁盘

**虚拟样板只允许自建终端碰（2026-12 收窄）。** 带磁盘的宿主（`DiskHostSupport`，以及批处理装配室）对外返回的
`getTerminalPatternInventory()` 不是盘上的样板：`DiskHostSupport` 给出 0 或 1 格**恒空的上传落点**，批处理装配室给出空栏。
样板访问终端这类没适配过的设备既看不见这些盘上的样板，也取不走。原因是取货在那边是"先读后清"两步——读得到就守不住
（读出去之后再清，扣账失败时盘还原封不动，等于白拿一张），而这条链上还有交换恢复、整行拖动等一圈边角。
落点只为"先找一个空行、再往里写"的上传器（EAE+ 的供应器侧上传）存在：写进来就落到第一张收得下它的盘上，读那一格永远是空的。

取走的唯一入口是自建终端的 `common/menu/pattern/PatternDiskTransfer.java`，口径三条：

1. **闸口**：网络与终端空白样板槽都拿不出这一张就当场拒绝（提示 + `[encoding]` 日志），不记账、不动盘。
2. **记账**：拿得出就先扣（槽优先、网络兜底，见 §2.4）。真扣失败（竞态）时才把这一张记成这张盘的债——
   欠账是兜底，不是"可以白拿"的许可。
3. **锁**：`PatternDiskApi#isIndebted` 的盘不许被取出整张。更狠的一条是**容器级收回存储接口**：只要磁盘栏里
   有一张欠着账，`DiskHostSupport.GuardedDiskInventory` 的 `extractItem` 与 `insertItem` 全拒——整栏不取不放，
   菜单、Shift 快移、漏斗与管道一并覆盖，内部路径（结清抵债、写档读档）走 `setItemDirect` 不受影响。

**适配设备走的门是 `api/VirtualPatternAccess.java`**：`patterns` / `take` / `write` / `move` 四个方法，扣账、抵债、
"盘间搬运不记账"的规则都在这里，自建终端的取走也调它——规则只有一份。适配设备不再自己读写
`DISK_CONTENTS` 组件；未适配的设备连盘上的样板都看不到（见本节开头）。

**对外上传的兼容口**：`DiskHostSupport#getTerminalPatternInventory()` 交出的不是盘上的样板，而是一格**恒空**的
上传落点（`UploadRow`）：读不到、取不走，只接写，写进来就按 `VirtualPatternAccess#write` 落到第一张收得下它的盘上。
它的开关是 `PatternDiskApi#uploadPolicy()`——扩展模组（EAE+ 的"找空行再写"）在场时才广告这一格，否则整栏大小为 0。
这样未适配终端既看不到虚拟样板，靠行扫描上传的设备又不会断。

对着同一格还有一套**显式接口**（PR #7 那三条，落地在新视图上）：`supportsTerminalUpload(inv)` 问"这栏能不能写盘"、
`isTerminalDiskRow(inv, slot)` 问"这一行背后是不是盘"、`uploadToTerminalDisks(inv, pattern, simulate)` 直接写盘；
已经握着视图的调用方走这一套，不必先找空行。`PatternDiskApi#uploadTarget(inv)` 现在返回的就是这格落点。

**二进制兼容面（只给按 12 版及更早编译的附属）**：`api/PatternDiskTerminalView.java`、
`api/PatternDiskRemoveInventory.java` 与 `api/PatternDiskHostView.java` 仍在，`PatternDiskApi#terminalView` 也仍在。
它们不是本模组的路，是附属的路：附属按"方法名 + 参数个数"探测入口，缺一个就整套集成下线（NEO ECO 21.3.0 探测
`terminalView`，0.9.16 删掉后它连样板磁盘都收不进样板总线与大型工作站接口）。这套视图不认欠账——取走只判网络
有没有空白样板，拿不出就拒绝，新代码仍走 `VirtualPatternAccess`。

**ECO 混入的耦合点**：NEO ECO 除了探测入口，还用 mixin 混进本模组（`mixins/ae2_pattern_disk/`），其中
`DiskHostSupportMixin` 要在构造末尾给磁盘栏装一个过滤器。它原先 `@Shadow` 那个私有字段，0.9.16 把字段声明类型
从 `AppEngInternalInventory` 换成 `GuardedDiskInventory` 后描述符对不上，**放弃混入应用、放下第一台供应器即崩**
（已在 ECO PR #214 改为调用 `getDiskInventory()`）。因此 `getDiskInventory()` 的名字与返回类型（`AppEngInternalInventory`）
属于协议的一部分：磁盘栏的字段类型、字段名随便改，这个访问器不能改名也不能换返回类型。

**防护缺口与兜底**：左键挖掘、扳手潜行拆除由 `common/logic/DebitedDiskGuard.java` 取消（方块与面板部件都认），
爆炸时把这一格从 `ExplosionEvent.Detonate` 的波及列表里摘掉。真被绕过去（别的模组直接写槽、命令）时不再留副本：
盘离开容器，账跟着盘走，容器不再有可取的存储接口，绕过去也没有别的出口。活塞推动与命令覆盖不拦——防护的目标是
让正常玩法没有赚头，不是防作弊。

### 4.3 磁盘清单同步

- 服务端扫网格里的宿主与磁盘槽，分配或沿用序列号（`DiskIndex`），先比一次内容版本快照；没变就不发。
- `DiskListPayload` 带上全部磁盘，`DiskHostListPayload` 带上"哪台机器装了哪些盘"，管理终端再加一层按需内容推送：客户端把它当前视口里的序号报上来（`VisibleDisksPayload`），服务端只回这些盘的内容（`DiskContentPayload`）。
- 行数在终端打开期间是冻结的：AE2 每会话按固定槽位数同步，所以被取走的行是就地清空，而不是从表里消失。

### 4.4 批处理的一次执行

推料 → 按通道分流（整批交付与攒过阈值的进重载通道，其余进轻载）→ 该通道静默窗口到期（或积压到批龄上限）→ `runLane` 逐条计划：先试摊销块（一个槽位一个变体的最大块），剩下的走单件；产出进 `SmoothReturnQueue`，按 tick 额度回网络；网络正在索要的 key 跳过平滑直接交。任何一步失败都回滚材料，作业留在队列。

能量在扣料之后、记账之前扣：材料能还，能量不能。

---

## 5. 网络协议

`network` 包共 10 个类，9 个是 payload，另有一个纯客户端的动画状态：

| 类 | 方向 | 语义 |
|---|---|---|
| `DiskListPayload` | 服务端→客户端 | 网格里所有盘的完整列表 |
| `DiskHostListPayload` | 服务端→客户端 | 按机器分组的磁盘清单（含空槽数） |
| `DiskContentPayload` | 服务端→客户端 | 客户端正在看的那几张盘的内容 |
| `AssemblerAnimationPayload` | 服务端→客户端 | 某个装配单元完成一次合成 |
| `VisibleDisksPayload` | 客户端→服务端 | 表格当前视口里的序号 |
| `TerminalViewStatePayload` | 客户端→服务端 | 隐藏空槽、选中盘、搜索范围 |
| `CellHostListPayload` | 服务端→客户端 | 元件管理终端的驱动器与存储元件清单 |
| `CellHostUpdatePayload` | 服务端→客户端 | 布局不变时同步改变的元件格位 |
| `CellNoticePayload` | 服务端→客户端 | 元件管理终端的聊天栏反馈消息 |
| `AssemblerAnimationStatus` | 仅客户端 | 动画状态，不上网 |

菜单里还有两套**字符串协议**，改名字等于改协议：

- `registerClientAction("...")` 的动作名（`encode`、`clear`、`setMode`、`transferToDisk`、`extractFromDisk`、`bindPrefix`、`renameDisk`、`refreshDiskList`、`cycleProcessingOutput`、`cycleProcessingInput`、`cycleProviderBlocking`、`setProviderBoost`、`setProviderBoostLimit`、`neoecoae:uploadPattern` 等）。客户端与服务端靠这些字符串配对，注释里写着"名字即协议"的地方不要动。
- `@GuiSync(n)` 的**注解值 n 就是协议键**。AE2 在菜单构造期按注解值反射注册同步项，同一个菜单里重复的 id 会当场抛异常；字段本身可以搬位置，n 不能改、也不能被第二个字段复用。

磁盘清单里的序列号也是协议的一部分：它必须在一个终端会话内稳定，客户端拿它说话，服务端拿它找盘。

---

## 6. 集成层

适配邻居的方式统一为：**按 mod id 门禁 + 每个特性各自守卫**。判据写在 `build.gradle` 的注释里——把"这个模组在场"和"这个模组的这个版本有这个特性"分开，落后版本的邻居不该让机器启动失败。

| 邻居 | 服务端 | 客户端 | 干什么 |
|---|---|---|---|
| AE2 WTLib | `integration/ae2wtlib` | `client/integration/ae2wtlib` | 两个无线终端 |
| NEO ECO AE Extension | `integration/neoecoae` | `client/integration/neoecoae` | 上传按钮、整批并行入口、大宗元件截断调级、ECO - FD 智能样板磁盘总线与大型集成工作站智能样板磁盘总线（编译期公开契约；总线界面走 AE 原生界面 JSON） |
| ExtendedAE | `integration/extendedae` | — | 装配矩阵样板磁盘核心：继承普通样板核心，可替代普通核心参与成型，9 个只经管理终端访问的磁盘槽 |
| ExtendedAE Plus | `integration/extendedae_plus` | `client/integration/extendedae_plus` | 往供应器上传样板的链路 |
| AE2 Crystal Science | `integration/ae2cs` | `client/integration/ae2cs` | 自装配供应器 + 谐振样板磁盘供应器（方块/面板） |
| Jade | `integration/jade` | — | 显示机器状态 |
| Polymorph | `integration/polymorph` | `client/integration/polymorph` | 多结果配方由玩家选 |
| InsaneAE | `integration/insaneae` | — | 量子 CPU 的整批派发：适配器注册表 + `BulkCraftingHandler`（上游 issue #19 / 1.1.3） |
| AE2 Lightning Tech / Thunderbolt Core | `integration/ae2lt`、`integration/ae2lt/batch`、`integration/ae2lt/matrix` | `client/integration/ae2lt` | 过载编码、封包与过载供应器；CPU 批量派发的 `BatchProviderResolver`（2.0.3 起）；天枢物质扭曲矩阵样板磁盘仓（结构上按 T3 样板仓接受，升级样板仓时只替换 T3 普通样板仓，可选混入） |
| Twin-Star（AE2 Gravity Tech 内嵌的 `twinstar_api`） | `integration/twinstar` | — | 批处理装配室的整批派发：登记 `PushBatchers` 适配器，引擎一次交多份 |
| JEI / EMI / IPN / JECH | — | `client/integration` | 配方导入、幽灵物品、整理、拼音搜索 |

客户端那边有个反复出现的写法：`ClientExtendedAEPlusCompat` 这类**把"带契约的邻居在场"变成一屏**的类。理由是编译期可选依赖的类型名一旦出现在总是加载的类里，缺那个模组的玩家就会在加载阶段炸掉；把名字关进只在门禁通过后才碰的类，缺了就只是一屏。

NEO ECO 的类型名与方法名集中在 `integration/neoecoae`：`NeoECOIntegration` 只做门禁与注册，带类型的桥各自成类。大宗元件的截断调级由 `EcoBulkCells` 一个适配器实现 `CellBulkCutoffCompat.Adapter`，编译期直接调上游的 `getCompressionChain` / `getCompressionCutoff`（21.2.12 起随发布件提供，故 `mods.toml` 把地板抬到 `[21.2.12,)`；装更旧的 ECO 时整包停在加载阶段）；终端只认中立接口，判定只看契约不看物品 id，所以 ECO 的大宗盘（含 MEGA 联动那批）与 21.2.12 新出的数字奇点物品存储矩阵走同一条路——后者要 Bigger AE2 在场才注册；MEGA Cells 自己那枚截断按钮仍走 `MegaCellsCompat`，不经过这条链。中立接口按「一张元件一个 `Site`」收口：聚合要看名单、格数与库存，句柄把这三样落在同一次解析上，读一律走 `stack.copy()`——上游查生效截断时会顺带做历史账户恢复并落盘，客户端算按钮状态不能写进真元件。元件管理终端的准入闸门另有一条桥 `EcoCellFormat`：它把「这张栈是不是存储矩阵」交给 ECO 自己的 `ECOStorageCells.isCellHandled` 回答，扫描器（总是加载的 common 代码）只认注册进来的中立探针，缺 ECO 时留在按接口名的兜底上。

**两条「整份重写」的红线**（聚合与快捷标记都踩过，改这两个域时先读这段）：

- **能写进去的只有配置槽里那一枚**。`Marker.item()` 是 `config.getStack(slot)` 那一枚，`Marker.cutoff()` 才是显示用的生效截断层——玩家调过级、或上游做历史账本恢复之后，两者本来就不是同一个物品。整份重写若拿 `cutoff` 当底稿，等于替玩家改标记，而且上游按链判定的结果与我们的计划对不上（实机表现：物品上看得见分区，元件标记槽里却是空的）。
- **撤不掉的标记不能假装撤掉**。ECO 在 `saveConfigInventory` 里会走 `protectOccupiedMarkers` → `canRemoveMarker`，把**仍被库存占用**的标记塞回去。所以 `CellBulkCutoffCompat.Site#occupiedKeys` / `canRelease` 必须在**计划**阶段被问到：撤不掉的链原地保留、不计「已清理」，已清理的条数只在写回真的成功后才累加（以前按计划记账，结果是标记被搬到前一台、后一台的重复照旧，回执还报了清掉几条）。

AE2 Lightning Tech 的封包与过载供应器**不做面板形态**：源项目两个 `Logic` 的构造写死具体方块实体类型，Part 无法复用，上游也不发行面板版本。本仓跟随这个形态取舍，不另起一套实现。

EAE 装配矩阵兼容走**新增核心部件**，不改造矩阵自带的样板槽：`integration/extendedae/AssemblerMatrixPatternDiskCoreBlockEntity` 继承 `TileAssemblerMatrixPattern`，结构校验按普通样板核心放行，可替代普通核心参与成型；但它不进入 `ClusterAssemblerMatrix#getPatterns()`——矩阵总界面看不到它的普通样板槽，`isVisibleInTerminal()` 返回 `false`，普通样板库存以 0 容量空库存隔离。9 个磁盘槽只通过 `IPatternDiskHost#getDiskInventory()` 给样板磁盘管理终端，不注册对外物品能力。磁盘里的分子装配台样板由自身 `ICraftingProvider` 向网络提供，`pushPattern` 转交 `cluster.pushCraftingJob`。

NEO ECO 兼容新增**ECO - FD 智能样板磁盘总线**（`integration/neoecoae/EcoPatternDiskBus*`）：方块继承 `ECOCraftingPatternBus`、方块实体继承 `ECOCraftingPatternBusBlockEntity`，复用 ECO 的可替换合成子系统成型、合成派发与样板访问终端；`getPatternSlotCount()` 返回 0 收起父类普通样板栏，`getPatternSlotInventory()` 改交给 `DiskHostSupport` 的 9 槽样板磁盘栏（`setFilter` 仅放行 `IPatternDisk`）。`FMLCommonSetupEvent` 中向 `ECOMultiblockParts` 注册 `Role.PATTERN_STORAGE` 语义部件，结构校验据此把它当样板总线。右键打开本模组 `EcoPatternDiskBusMenu`：与 AE2 其它界面一样走 AE 原生界面 JSON（`assets/ae2/screens/ae2_pattern_disk/eco_fd_pattern_disk_bus.json`），界面里是一行 9 个样板磁盘槽，槽覆盖层换成 `states.png`。与 EAE 磁盘核心不同，本模组方块**不注册** `ItemHandler` / `GENERIC_INTERNAL_INV` 能力，只注册 `IN_WORLD_GRID_NODE_HOST`；磁盘槽经 `IPatternDiskHost` 供管理终端发现，盘上配方由父类 `PatternDiskSupport` 辅助样板链提供。

NEO ECO 兼容另有**大型集成工作站智能样板磁盘总线**（`integration/neoecoae/EcoLargeIntegratedWorkingStationPatternDiskBus*`）：继承 `ECOLargeIntegratedWorkingStationInterface` 与 `ECOMachineInterfaceBlockEntity<NEIntegratedWorkingStationCluster>`，同样用 `DiskHostSupport` 提供 9 个仅收 `IPatternDisk` 的磁盘槽，界面走 `EcoLargePatternDiskBusMenu` 与 AE 原生界面 JSON（`assets/ae2/screens/ae2_pattern_disk/large_workstation_pattern_disk_bus.json`），共用 `pattern_disk_bus.png` 底图。ECO 自带的样板供应器是 final 且强绑定界面方块实体，本方块用 `EcoLargeWorkstationDiskPatternProvider` 复制精简其工作站派发逻辑（并行批派发、结果/中止解锁、样板目录写入磁盘），并通过 `ae2_pattern_disk.neoecoae.mixins.json` 的两条可选混入接入 ECO：结构校验把样板总线位置扩展为接受本方块，工作站控制器在配方完成/中止时把结果转交本机供应器。两个 ECO 样板磁盘总线方块模型都只在本地保存正面贴图，其余面直接引用 `neoecoae:block/crafting/*` 与 `neoecoae:block/working_station/*` 原版贴图。

---

## 7. 资源、混入与访问

- `assets/ae2_pattern_disk`：`lang`（含 `_zh_cn`）、`models`、`blockstates`、`textures/guis`（终端贴图按 512 网格切片）
- `data/ae2_pattern_disk`：`recipe`、`loot_table`、`tags`
- `assets/ae2/screens/ae2_pattern_disk/`：终端布局 JSON（每台机器一份，当前 22 份，改布局先改这里）
- `ae2guide` 与 `ae2guide/_zh_cn`：GuideME 指南，中英各一份——**两份要同步改**；页内**不放合成配方展示**（`<RecipeFor>` / `<RecipesFor>` / `<Recipe>` 一律不用），配方统一由 JEI/EMI 呈现——配方一改，手册里的配方就成了过时的说法，而它没人会去更新。依赖可选兼容模组的页面在 frontmatter 写 `required_mods`（如 `- ae2lt` / `- ae2ltpp` / `- ae2cs`，取反用 `!modid`），由 JarJar 内嵌的附属模组 Guide Mod Integration（`io.github.lounode:guide_mod_integration`，取自其 GitHub Release 资产）在页面落表前整页过滤；索引页里指向这些页面的条目用 `<OptionalSection modId="...">` 包住，避免页面被隐藏后链接报 “Page does not exist”。
- `ae2_pattern_disk.mixins.json` + `src/client/java/.../mixin/KeySortersMixin.java`（**客户端源集**）：AE2 物品网格"按 mod"排序在组内比字符串，于是 16k 排在 1k 前；混入在比较器构造处插一脚。只在当前屏幕是本模组终端、"数值排序"开着、且档位是 mod 时生效；`require = 0` 加 `required: false`，AE2 改签名时它只是静默失效
- `ae2_pattern_disk.ae2lt.mixins.json`（可选配置，`required: false`）：仅当 `ae2lt` 在场时由 `Ae2ltMixinPlugin` 放行，在 `MatrixControllerBlockEntity.upgradePatternStorage` 入口拦截：玩家拥有本模组的「天枢物质扭曲矩阵样板磁盘仓」物品时，只把矩阵内普通 T3 样板仓原地替换为磁盘仓（原有普通样板优先由控制器 `insertToNetwork` 存入矩阵端口所连的 ME 网络，只有网络放不下才掉落，避免 `MatrixPatternStorageBlock` 同族替换时被上游 `onRemove` 跳过），T1/T2 仍按上游规则用升级材料升到 T2/T3（创造模式同样按上游规则升级）；无磁盘仓物品时原样放行上游逻辑。
- `ae2_pattern_disk.neoecoae.mixins.json`（可选配置，`required: false`）：仅当 `neoecoae` 在场时由 `NeoECOMixinPlugin` 放行，两条混入分别扩展大型集成工作站结构校验以接受本模组样板磁盘总线，以及把工作站控制器的配方结果/中止通知转交本模组供应器（原逻辑写死只认原版接口方块实体）。
- 同一份混入配置的 `mixins` 列表另有 4 个服务端混入（**主源集**）：`CraftingCpuLogicBatchMixin` 在 `executeCrafting` 的 HEAD 尝试把 CPU 库存里的整批原材料交给实现了 `BatchPatternReceiver` 的供应器（批处理装配室），每次整批交接计 1 次 CPU 操作；`ExecutingCraftingJobBatchMixin`、`TaskProgressAccessMixin`、`ElapsedTimeTrackerAccessMixin` 只暴露任务表、剩余份数与容器计时入口。回退由 `CpuBatchGuards` 统一处理：NEO ECO / 万象构序按所有权查询让路；Thunderbolt、InsaneAE、ae2lt 等会改 CPU 但没有所有权查询口的邻居在场时全局停用本注入；交接前失败回滚 CPU 库存，接收方接下后的记账异常只暂停任务、不回滚材料。混入优先级 500，失效方式同样是 `require = 0` 加 `required: false`。
- `accesstransformer.cfg` / `mods_accessor.cfg`：访问 AE2 的非公开成员

---

## 8. 构建与开发

```bash
./gradlew compileJava compileClientJava   # 改完先跑这个
./gradlew assemble                        # 全量（含 client）
./gradlew runClient                       # 开发客户端
```

依赖的凑法（`libs/*.jar` 不在版本控制内）：

- AE2 / GuideME：在 `gradle/libs.versions.toml` 里声明，`compileOnly`（AE2 另加 `accessCompileOnly` 与 `clientCompileOnly`），运行时由整合包提供。
- JEI / EMI：`clientCompileOnly`，只是编译期 API。AE2WTLib / Jade / Polymorph / IPN 经 maven 或 CurseForge 自动解析，不需要本地 jar。
- NEO ECO：`compileOnly` / `clientCompileOnly` 与开发运行期都用 CurseForge 发布件 `curse.maven:neo-eco-ae-extension-1460639:10737229`（21.3.3，2026-12-30）。不再需要本地 jar，也没有 `-PecoApiJar` 这类快照开关。本模组在 `mods.toml` 里把它的地板写成 `[21.3.0,)`，原因有两个：大宗压缩链的两个查询从 21.2.12 起随发布件提供（集成层编译期直接调用）；而 21.3.0 把 `ECOStatefulBatchCalculator` 一类非 api 类型搬进 `grid/**`，`ECOFastPathDispatchProvider.Preparation` 的构造器描述符因此改变，批处理装配室的 FastPath 适配器只在新描述符上可解析——旧 ECO 上不是加载期报错，而是派发时 `NoSuchMethodError`。装更旧的 ECO 时整包停在加载阶段（FML 只用 systemMods 构加载列表，报错屏点名这条区间）。21.3.0 整包 1695→1957 个类、715 删 977 增，但 `api.*` 零删除（191→203），本模组绑定的 10 个 api 类型公开签名逐字相同，因此 `src/` 无需改动。运行期 `Neo ECO Prototype` 现为 1.6.1（2026-12-31，CF 10765948），它要求 `[21.3.3,)`，与 ECO 21.3.3 精确配对；ECO 21.3.2 另把 ae2lt 抬到 `[2.1.5,)`、molecularmanipulator 抬到 `[21.3.1,)`，开发环境已同批升到 ae2lt 2.1.5 / OmniSequence 21.3.1.3 / Applied Enhancements 1.2.4。21.2.11 起 `ECOFastPathFacade` 会经 `ECOParallelCraftingProviders` 发现本模组的适配器（上游 issue #134），批处理装配室的 `long` / `BigInteger` 大批量入口随之生效；21.3.0 又给同一个类加了 `registerFastPath` / `pushForJob` / `ownsJobPush` / `findFastPath`（纯新增，我们没有改用）。ECO 总线与大型集成工作站总线界面已改为 AE 原生界面 JSON，不直接使用 LDLib2；但 ECO 父类签名仍暴露 LDLib2 类型，编译期仍需补 `maven.modrinth:ldlib:KAvbtdoP`（2.2.52）、`dev.vfyjxf:taffy:1.1.5`、`org.appliedenergistics.yoga:yoga:1.0.0` 的 `compileOnly` / `clientCompileOnly`（后两者是 LDlib 2.2.52 jar 内嵌 jarjar 的同一版本，运行期由 `localRuntime` 的 LDlib 提供）。
- 闪电科技 3.0.0 预览线：2026-12-29 开发环境升到 ae2lt 3.0.0-pre-alpha.1 / ae2ltpp 1.2.5-alpha.1 / Thunderbolt Core 2.1.0。ae2lt 3.0.0 的过载供应器新增真空卡，过载样板磁盘供应器经 `OverloadedVacuumCompat` 反射探测补齐槽位与面板（旧版 2.x 不加载新类型）；`mods.toml` 的 ae2lt 上限放到 `[2.1.2,4.0.0)`，因为 FML 把 3.0.0-pre-alpha.1 判在 `[2.1.2,3.0.0)` 外会整包拒载。ECO 21.3.2 的 `ThunderboltPlanningEngineMixin` 曾以 `ThunderboltV2PlanningEngine.createSession` 为目标而在 Thunderbolt 2.1.0 上混入失败，当时暂摘了 ECO 与配套 Prototype 的 `localRuntime`；2027-01-01 随 ECO 21.3.3（修复「部分 Thunderbolt 版本下启动崩溃」）恢复两段 `localRuntime`，配套 Prototype 同批升到 1.6.1。
- ExtendedAE：`compileOnly` / `clientCompileOnly` 用 `curse.maven:ex-pattern-provider-892005:9884657`（2.2.44，与开发运行期同一件）及 `io.github.glodblock:Glodium:1.21-2.2-neoforge`，供装配矩阵样板磁盘核心继承普通样板核心参与成型；运行期仍按 `extendedae` 在场门禁注册，缺席时整套方块不出现。
- ExtendedAE Plus：`compileOnly` / `clientCompileOnly` / 开发运行期都用 CurseForge 发布件 `curse.maven:extendedae-plus-1337639:9677920`（1.6.4.2，2026-11-18）。这个版本带本模组要的终端兼容层接口（`IPatternUploadMenu` / `IPatternUploadTerminal`，1.6.2 没有），并已修掉 1.6.2 与旧 JEI 的 `BookmarkOverlayMixin` 包路径不兼容；它同时把 JEI 可选地板抬到 `[19.64.0.455,)`，所以 2026-12-21 把 `gradle/libs.versions.toml` 的 JEI 抬到 19.64.0.455（先试过最新 19.76.1.484，但 JEI 后继版本移除了 Data Energistics 3.4.0 JEI mixin 依赖的 `RecipeTransferService` 私有 5 参 `transferRecipe`，进世界即崩，故回退到恰好满足地板的版本；GuideME 同步升 21.1.22 以满足 AE2LT 2.1.5 的 `[21.1.22,)` 地板）。不再需要本地 jar；`-PeaePlusJar=<路径>` 保留为应急覆盖。
- AECS：放到 `libs/ae2cs-1.21.1-1.3.0.jar`，只作运行时。**这份仍是本地件**：CurseForge 的 1.21.1 发布版停在 1.2.1（2026-07-24），Modrinth 有 1.3.0+alpha 预发布（2026-11-18）；本地 1.3.0 保持 9-28 构建未替换（本仓编译期另走 `1.21.1-1.2.1` 的公开类）。
- InsaneAE：`compileOnly` 与 `localRuntime` 都用 CurseForge 发布件 `curse.maven:insaneae-1627326:10408021`（1.1.5，2026-12-18；2026-12-21 由 1.1.3 升），只取 `quantum` 包的 `BulkCraftingHandler` 与 `BulkCraftingProviderAdapters` 两个类型，引用全在 `integration/insaneae`。2026-11-07 起**常驻开发运行期**（`runClient` / `runServer` 都装），用来实机验证整批派发；它对 AE2 的合成 CPU 有 mixin，而默认环境里 ECO / 万象构序 / 闪电科技同样改派发链路，共存出问题时用 `-PnoInsaneae` 摘掉做对照。注册口从 1.1.3 起才有，装更旧的 InsaneAE 时由 `InsaneAEIntegration.register()` 的 `catch` 让这一项集成安静退场，所以 `mods.toml` 写 `*` 而不是地板。
  同批把开发运行期的 AppliedFlux 从 Modrinth `4x40hq9D`（2.1.5）换成 CurseForge
  `curse.maven:applied-flux-965012:9288549`（2.1.7），2026-12-21 再升到 2.2.1（CF 10326147）：InsaneAE 把 appflux 列为可选
  `[1.21-2.1.6-neoforge,)`，FML 对**已安装**的可选依赖同样查区间，低于地板会在 pre-loading 直接拦下整包；
  本仓的 AppFlux 集成走反射、不绑它的类型，换件不需要改代码。
- Thunderbolt Core：`compileOnly` / `clientCompileOnly` / `localRuntime` 同为
  `maven.modrinth:thunderbolt-core:2.1.0`（2026-12-29 由 2.0.4 升；同批 ae2lt 3.0.0-pre-alpha.1、ae2ltpp 1.2.5-alpha.1，因 ae2lt 3.0.0 要求 `[2.1.0,3.0.0)`）。2.0.3 起 `integration/ae2lt/batch` 编译期直接调
  `BatchProviderAdapters` / `BatchProviderResolver` / `IBatchCraftingProvider`：CPU 自己提取并记账材料，
  适配器只拿到单份只读模板，缩放成总量后交给机器的 `acceptPatternBatch`，返回值换成「未接受份数」。
  门禁按 `thunderbolt` modid（API 在库里，AE2LT 本体把它列为必需前置 `[2.0.3,3.0.0)`）；
  `mods.toml` 写 `*` 不设地板，旧版由 `ThunderboltBatchIntegration.register()` 的 `catch` 安静退场。
  登记时机按上游约定放在 `commonSetup` 的串行 `enqueueWork`，不在模组构造期。
- Twin-Star（AE2 Gravity Tech 内嵌的 `twinstar_api`）：`compileOnly` / `testImplementation` 指向
  `lumina1104vt:Twinstar:21.0.1.2`，走 `build.gradle` 里那条只限 `lumina1104vt` 的 ivy 仓库
  （`https://github.com/lumina1104vt/Twinstar/releases/download/<tag>/twinstar-<tag>.jar`）。只用来编译
  `PushBatcher` / `PushBatchers` 两个类型，不随产物分发；上游删件或换包时用 `-PtwinstarJar=<路径>` 覆盖。
  运行期按 `twinstar_api` 的版本门禁登记（`TwinStarSoftDep`，21.0.1.2 起才有整批推送口），`mods.toml`
  因此写 `*`。

---

## 9. 维护者要守住的东西

**协议面，只搬逻辑不搬标识**

- 客户端动作名、`@GuiSync` 的注解值、NBT key 字面量、序列号语义、`api` 包的签名。每台设备自己的键见它的 `saveAdditional` / `writeToNBT`：批处理装配室是 `cell0..8`、`cellPriority0..8`、`cellMode0..8`、`disks`、`upgrades`、`fastBatchMode`、`pendingOutputs`；样板磁盘供应器是 `blockingMode`、`boostEnabled`、`boostLimit`；转存器是 `inv`、`direction`、`mode`、`faceMask`、`patternAccumulator`（老存档只有 `mode` 的 `STORE`/`COPY` 在读取时映射到导入方向的转存/复制）；自装配是 `crafted_contents`。

**线程边界**

- 一切元件访问、网格调用、世界访问在服务端 tick 线程。
- 唯一允许出线程的是样板分析，池子尺寸由速度卡定，线程是 daemon 且最低优先级，关闭挂在 `setRemoved` 上（漏了就是每台被拆的机器留一组线程）。

**状态一致性**

- 批处理窗口那一组状态（下单线程上的 `queue`、`lastArrivalGameTime`、`backlogSinceGameTime`、`lastRunJobs`、`shortRunStreak`，加上方块实体上的 `lastActivityGameTime`、`idleFlushDone`、`returnStalled`、`lastHandedPattern`）默认只在服务端 tick 线程读写。通道那五项住在 `BatchLane` 里，每个样板各持一条下单线程；拆解时不要复制成两份，要共用同一个持有者。`fastBatchMode` 与元件配置（`CellSlotSettings`）不算——它们是会存进存档的设置。

- **供应器的两条自管路径**（智能阻挡、发配倍增）不经过父类 `PatternProviderLogic.pushPattern`：
  - 锁定合成只能靠 `resetCraftingLock()` 补上（父类 `onPushPatternSuccess` 是 private），不要动那行调用；
  - 档位 `ALL` 走倍增时，阻挡判据由 `containsAnyPatternInput()` 自己重放（父类只在它自己的 pushPattern 里判）；
  - 档位 `SMART` 用「目标归属记忆 + 原版并集阻挡」：`ProviderTargetOwnership` 按（相邻坐标 + 接入面）记住上次成功投递的样板，带方块/方块实体身份校验；`CanonicalPatterns` 在每次 `updatePatterns()` 重建时按 equals 让旧样板认领新解码对象，保证归属比较的身份稳定。同归属放行；未归属且 `allPatternInputs()` 命中才挡；归属不落盘，读档、拆机、换档时 `resetTargetMemory()`。`SMART` 也把 AE2 的 `BLOCKING_MODE` 写 YES（与闪电科技同样板模式同构，第三方口径一致），实际投递走本类自管路径。机器分支（`ICraftingMachine.acceptsPlans()`）不做阻挡，直接交回机器原子接收；
  - `SMART` 的判定统一走 `ProviderBlockingRules.isBlocked(owned, containsAnyPatternInput)`；**不要退回「目标里出现样板输入以外的物品就挡」的补集扫描**——机器里的升级卡、产物、内部缓冲都会被当成外来物，目标永久锁死（0.9.21 的反馈根因）；
  - 发配倍增的合并表 `pendingBatches` **会进存档**（`writeToNBT` → 编码样板物品 + 每份按槽的输入；`readFromNBT` 只搬原始 tag，首个 tick 有 `level` 时才解码）。落地判据是「玩家设的份数上限」（`BoostMergeLimit.isDue`）或「发送方停手满 `QUIET_TICKS` 个 tick」。**不能恢复成每 tick 无条件清空**——那会把 IO 次数绑到 tick 数上，合并形同虚设，原材料会陆陆续续单独写进目标。填 0（不设限）时只剩停手判据，发送方一直不停手就一直在攒：那是有意的取舍，要上界就填数字，不要用计时去偷懒。两种形态都由宿主 tick 逼一次——方块形态是 `AbstractDiskPatternProviderBlockEntity#serverTick`，面板形态是 `AE2PatternDisk` 里注册的 `LevelTickEvent.Post` → `AbstractDiskPatternProviderPart#pumpLogic(level)`（部件没有方块实体那种 tick 回调，网格的 tick 服务槽归 AE2 的供应器逻辑，所以走世界 tick）。
  - 写入存档的撺批份数有硬上限 `MAX_PERSISTED_BATCHES`（512）：超出部分只留在内存，`0`（不设限）时不封的话一张大订单能把存档搅到数 MB。
  - 退回网络失败的材料进 `pendingReturns` 缓冲（也进存档），每 `QUIET_TICKS` 重试一次；**不能改成掉在地上**——掉落物会过期、玩家也未必在场，那是不可回滚的丢料。只有拆机（`addDrops`）才掉。
  - **批处理装配室没有接收侧撺批层**：它收到即写元件。它面对的是 ECO 的整批交付（`eco$pushPatternBatch` 本来就一次一大批）与 AE2 的单份推送，两者都由 `availableParallelSlots` / `acceptPatternBatch` 的容量自限控制节奏，不在设备侧再攒一层。
  - **锁定合成在这两档下退化为不锁**：`resetCraftingLock()` 只能清掉锁定，无法按 `LOCK_UNTIL_PULSE/RESULT` 重新武装（那在父类 private 的 `onPushPatternSuccess` 里）。

- **产物抽取**（`ProviderExtractionMode` + `ProviderExtractionPacing`）：
  - 节拍只能靠宿主的 tick：方块形态是 `AbstractDiskPatternProviderBlockEntity#serverTick`，面板形态是同一个 `LevelTickEvent.Post` → `AbstractDiskPatternProviderPart#pumpLogic(level)`（合并交接与抽取共用这一处；部件没有方块实体那种 tick 回调，网格的 tick 服务槽归 AE2 的供应器逻辑）。面板的在场表是 `AbstractDiskPatternProviderPart.LOADED`（弱引用 + 同步包装），登记/注销在 `addToWorld`/`removeFromWorld`，不要移到 `onAddedToWorld/onRemovedFromWorld` 那两个子类钩子里——陨石面板覆写了钩子且不调 super。
  - 白名单是已装样板的 `getOutputs()`（`allPatternOutputs()`，`updatePatterns()` 时失效）：抽非白名单物品等于把机器里的原料与工具一起搬走。**不做「同时也是输入」的剔除**——那会把链式生产（A 产 X、B 吃 X）的中间产物永久排除，表现为「抽取好像没生效」，见 `allPatternOutputs()` 的注释；代价是这类中间产物会被抽回网络，已写进指南提示分供应器。
  - 抽取顺序是「问目标能抽多少 → 问网络能收多少 → 按较小者实抽 → 实插」，网络中途装不满时把余量 `insert` 回目标；不能反过来先抽后查，因为退回失败就是净丢。
  - 快速档的间隔翻倍是纯算术，锁在 `ProviderExtractionPacing`（有单测），不要在逻辑里另写一份。
  - **退避进度不落盘**：NBT 只存档位。读档、换档后的初始间隔恒为 1 tick（`FAST_START_INTERVAL`）——否则「快速档初始间隔 1 tick」不成立，重启一下就要等上一次退避到的上限（目前 20 tick）。

**屏幕与布局文档**

- `PatternDiskProviderScreen` 被两份设备共用：普通供应器与自装配（陨石）供应器。布局拆成三层：
  - 基底 `assets/ae2/screens/ae2_pattern_disk/pattern_disk_provider_base.json`：背景、槽位、共用字样、控件，以及 `common.json` / `player_inventory.json` 两个公共 include；
  - 派生 `pattern_disk_provider.json` 与 `meteorite_pattern_provider.json`：只写 `helpTopic` 与 `text.dialog_title`，其余全靠 include。
- `MarkedPatternDiskProviderScreen`（标记式供应器）继承泛型化后的 `PatternDiskProviderScreen` 复用整套左侧工具栏，但**自带一份完整布局文档** `marked_pattern_disk_provider.json`：它的背景、槽位与控件都与两台磁盘供应器不同，不参与 `pattern_disk_provider_base.json` 的基底/派生两层。`ProviderScreenLayoutTest` 把它一起列进覆盖表。
- 新增一个「从布局文档取控件」的 `widgets.add*` 调用，写进**基底**即可，派生自动拿到。漏写时 AE2 的 `ScreenStyle.getWidget` 会抛 `IllegalStateException: Screen is missing required widget`，而这个异常发生在开屏的网络处理器里——后果不是画错，是玩家开界面时被踢下线。`ProviderScreenLayoutTest` 沿 include 链守着这条。
- 不要在两份派生文档里重复 include 公共文档（`common.json` 等）：AE2 的 `StyleManager` 用 `Set` 记录已加载文件，同一文件在一次加载里出现两次会抛 `IllegalStateException: Recursive style includes`。公共文档只在基底写一次，测试也会查这一点。
- 合并语义（AE2 `StyleManager.combineLayers`）：顶层键（`background`、`helpTopic`、`$schema`）后层整体覆盖；`slots` / `text` / `palette` / `images` / `terminalStyle` / `widgets` 按键合并，同名子对象整体覆盖（所以派生写 `dialog_title` 必须写全的 `text` + `position`，不能只写一半）。

**日志**

- "同一个原因只报一次"是规矩，不是可选项。产物卡住时每 tick 都会重试，无条件打日志会刷屏；诊断卡住的机器要知道的是原因本身。相关实现见 `ProductDelivery.report`。

**拆解边界（什么时候该抽，什么时候别抽）**

抽出去的东西要能独立读懂、不反向依赖上层。判据是三个"不"：不用菜单服务（`getPlayer()`、`sendClientAction`、`notify*`、`sendPacketToClient`）、不拿 `GuiGraphics`、不是 AE2 契约方法（`writeToStream` / `readFromStream` / `saveAdditional` / `loadTag` / `tick` / `broadcastChanges` / `quickMoveStack` / `initializeContents`）。

反过来说，下面这些**故意不抽**，动它们之前先想想：

- 批处理的入队窗口与输出回送：队列被 NBT、取消、执行、回送等多处共享，抽出去是把共享可变状态换成跨对象协议。
- 编码菜单的写盘 / 取盘 / 空白样板记账：与 `getPlayer()`、回执、`ExtractRequest` 强耦合，抽完只剩同名转发。
- 编码菜单里的"待处理客户端输入"：字段经 `registerClientAction` 字符串协议读写，名字表必须留在菜单。
- 管理屏的几何与命中测试：持有屏幕可视状态，抽走得把 `offsetX`、`mouseX`、`scrollOffset`、可见行全打包成参数对象。

**注释里带原因的，别当废话删**

`CellBuffer` 的"全有或全无"、`SmoothReturnQueue` 的额度与优先通道、`ProductDelivery` 的"失败只报一次"、`PatternPlanCache` 的余料约定、`DiskPatternView` 的"缓存拿引用做键"——这些都是踩过坑写下来的。改动前先读完整段。

新写的注释从简：只写接口约束与不显然的前提，不写改动沿革与成因复盘。

---

## 10. 常见改动指引

**加一台新设备**：`AEPatternRegistries` 注册（方块、物品、方块实体、菜单）→ `common/block` 方块类 → `common/block/entity` 方块实体 → `common/menu` 菜单 → `client/gui` 屏幕 → `data/ae2/screens` 布局 JSON → `assets/.../lang` 两份语言文件 →（可选）`integration/jade/provider` 状态显示。

**加一个邻居适配**：新建 `integration/<邻居>`，客户端侧放 `client/integration/<邻居>`；门禁写在独立的小类里（照 `AecsSoftDep` 或 `ClientExtendedAEPlusCompat` 的写法），不要让编译期可选类型的名字漏进总是加载的类。

**加一个磁盘容量档**：`PatternDiskTier` → 物品注册 → lang 两份 →（若档位参与排序）`client/sort/SortTiers` 的配置。

**加一个配置项（含聊天栏开关）**：配置类 → 两份 lang 各补标签与 tooltip → 若属于聊天栏开关，还要进 `ChatMessageSwitches` 的表。**NeoForge 配置屏的兜底键形态要记住**：兜底键是「模组 id + `.configuration.` + **本节内的局部名**」，不是全路径 ⇒ 值键必须在 `define` 前用 `builder.translation(...)` 显式登记；节键要 `builder.translation(全路径)` **后紧跟** `builder.push(同路径)`（顺序不能反：先 `push` 的话，后设的键会被下一个 `define` 当成值键吃掉，节上反而没有键）；且 `section()` 必须排在所有 `comment()` **之前**（`push` 会把当时悬着的注释当成该节的注释收走）。收在 `ChatMessageSwitches.define` / `.section`。漏登记就表现为界面直接显示原始键名；节缺 `.button` 键则回退平台自带的「编辑 / Edit」。所以每个**有子节**的节都要在两语 lang 里补一条 `ae2_pattern_disk.configuration.<节路径>.button`（只有有子节的节才画按钮，叶子节不需要）；配置屏标题键 `ae2_pattern_disk.configuration.title` 带一个 `%s`（模组显示名）。

**改终端布局**：`assets/ae2/screens/ae2_pattern_disk/*.json` 是唯一布局源，屏幕代码只按它给的位置摆放。能进文档的不止坐标：控件尺寸（`widgets.*` 的 width/height，面板的 `getBounds` 读它）、贴图切片（`images`，管理终端的表头带/六条行带/尾饰带/空槽格都在那里）、文字颜色（`palette`，`style.getColor(PaletteColor.X)`）都归文档。管理终端的行高、表头高、尾饰高与格距是从 `images` 切片的 srcRect 反推的，不再抄写常量——但同一份文档里 `terminalStyle` 的 header/row/bottom 与 `images` 的对应带高必须一致（前者算面板总高，后者反推行数）。控件在代码里必须按 id 注册（`widgets.add`）：文档有键而代码没注册，那块永远不出现；代码注册而文档没键，开屏即抛 `IllegalStateException`。

后一种已惹过一次祸：批装屏加 `addOpenPriorityButton()` 时没同步 `batch_molecular_assembler.json`，玩家点开 GUI 就被踢（`Screen is missing required widget: openPriority`，抛在屏幕构造期，NeoForge 拿不到屏幕实例）。改布局或加控件后跑一遍：

```bash
node tools/check-screen-widgets.cjs .
```

它核**本仓这 14 个屏幕/面板类里按 id 取控件与贴图的调用**（`widgets.add*("id")`、`style.getWidget` / `style.getImage`、`addOpenPriorityButton()`）是否已在对应文档里声明；`widgets.*` 与 `images.*` 两个键空间都查，动态拼接的 id（`modePanel0..3`）按「从 0 起连续编号」判定。退出码 0 = 全部已声明，1 = 有未声明，**2 = AE2 公共段落未取到、部分项无法判定——2 不算通过**。没登记映射的屏幕类会被指出来，不静默放过。

**改聊天栏消息**：一条消息有三处落点——发它的代码（`tell` / `notice` / `showLocalNotice` / `displayClientMessage`）、配置里那一个开关（客户端表在 `AEPDConfig`、服务端表在 `AEPDCommonConfig`）、两语 lang 的三个键（消息本体 + 配置标签 + 同键 `.tooltip`）。删一条就三处一起删；漏掉发出点最麻烦——`Component.translatable` 查不到键不报错，玩家会在聊天栏看到键原文串，而 `compileJava` 毫无反应。改完跑一遍：

```bash
node tools/check-chat-message-keys.cjs .
```

它核**代码里发出的每个消息键是否都在两语 lang 里**（含 `NOTICE + "后缀"` 那种只写后缀的写法）、**每条开关是否配齐三处键**、两语键集是否相等；动态拼接的前缀（`void_mode.`、`disk_refused.`）按「至少有一个键兜底」判定。退出码 0 = 全部对齐，1 = 有键对不上，**2 = 没找到 lang / 源码目录，或语言文件不是合法 JSON，这次没核完——2 不算通过**。它的盲区写在脚本头部：`notice(NOTICE + 变量)` 这种**运行时才拼出的键它看不见**（上一轮踩的 `…notice.null` 正属此类，当时是靠字面痕迹才被拦住）、动态前缀只判「至少一个兜底」而不逐个后缀核、lang 孤儿键与屏幕样式 JSON 里 `"translate"` 引用的 GUI 文案键都不看——**通过只说明字面键对齐，不等于这类 bug 绝迹**。

**改交互提示（tooltip）的键**：编码终端磁盘列表与管理终端磁盘格各有一套手势提示，键名相近但语义不同，不要合并——`ae2_pattern_disk.tooltip.disk.click`（左键写盘）与 `.right_click_mark`（右键打标）属编码终端；`gui.ae2_pattern_disk.management_terminal.tooltip.disk.right_click`（右键选中为写入目标）与 `.shift_right_click`（Shift+右键打标）属管理终端。手势改了就同步改键名，别留“名字还在说旧手势”的键。

**动 API**：`api/package-info.java` 写明这个包是稳定面。改签名等于破坏第三方兼容，改之前先在 `../CHANGELOG_UNRELEASED.md` 记一笔。
