# 未发布改动

本文件累积下一个版本的玩家可见改动；发版时整段并入 `CHANGELOG.md`，步骤见 [docs/CHANGELOG_STYLE.md](docs/CHANGELOG_STYLE.md) 第一节。

## [未发布]

### 改进

- 改进**批处理装配室的 CPU 送料**：无其它模组接管合成 CPU 时整批交接原料，有接管时自动回退
- 改进**批处理装配室的配方核对**：支持可替换输入配方，按样板声明与实际配方筛选合法替代品
- 改进**批处理装配室的加速卡与元件配置**：每条样板独立下单线程并各自计时，线程数随加速卡翻倍至最多 16 条；每个存储元件可单独设置优先级与玩家／自动化请求来源筛选，主界面每个已装元件的槽位上方提供齿轮设置入口
- 改进**终端搜索栏**：磁盘搜索栏专注按标记搜索，不再需要 `#` 前缀；补充标记搜索与样板内容搜索的占位文案、提示语，以及过滤模式按钮的档位提示；额外搜索栏均支持右键清空

### English

- Improved **batch assembler CPU feeding**: batches material hand-over when no mod owns the crafting CPU, falling back automatically otherwise
- Improved **batch assembler recipe verification**: supports substitutable recipe inputs, filtering valid alternatives against the pattern declaration and actual recipe
- Improved **batch assembler acceleration cards and cell settings**: each pattern gets its own order thread and timer, with thread count doubling per card up to 16; each storage cell can configure its own priority and player/automation request source filter, with a gear button above each occupied cell slot
- Improved **terminal search bars**: the disk search bar now searches marks only without a `#` prefix; added dedicated placeholders and tooltips for mark search and pattern content search, reworked the filter mode button tooltip, and made every extra search bar clear on right click
