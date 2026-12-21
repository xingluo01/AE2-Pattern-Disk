# 未发布改动

本文件累积下一个版本的玩家可见改动；发版时整段并入 `CHANGELOG.md`，步骤见 [docs/CHANGELOG_STYLE.md](docs/CHANGELOG_STYLE.md) 第一节。

## [未发布]

### 改进

- 改进**批处理装配室的 CPU 送料**：无其它模组接管合成 CPU 时整批交接原料，有接管时自动回退
- 改进**批处理装配室的配方核对**：支持可替换输入配方，按样板声明与实际配方筛选合法替代品
- 改进**批处理装配室的加速卡与元件配置**：每条样板独立下单线程并各自计时，线程数随加速卡翻倍至最多 16 条；每个存储元件可单独设置优先级与玩家／自动化请求来源筛选，主界面每个已装元件的槽位上方提供齿轮设置入口

### English

- Improved **batch assembler CPU feeding**: batches material hand-over when no mod owns the crafting CPU, falling back automatically otherwise
- Improved **batch assembler recipe verification**: supports substitutable recipe inputs, filtering valid alternatives against the pattern declaration and actual recipe
- Improved **batch assembler acceleration cards and cell settings**: each pattern gets its own order thread and timer, with thread count doubling per card up to 16; each storage cell can configure its own priority and player/automation request source filter, with a gear button above each occupied cell slot
