# A9 客户端实机验收与修复报告（0.4.1）

本文记录对 `mornfire/ymondf` 主分支（基线 `80ab31a`，版本 `0.4.1`）执行 [A9 客户端验收执行包](A9-CLIENT.md) 与 [验收清单](ACCEPTANCE.md) 共 54 条用例的完整客户端/服务端实机结果，以及针对实机复现的 **9 项代码/数据缺陷** 的修复与二次复验结论。

---

## 1. 验收环境

| 项 | 配置 |
| --- | --- |
| 游戏 / 加载器 | Minecraft 1.21.1 + NeoForge 21.1.267（真实 OpenGL 客户端 + 本地专用服务端） |
| Java | Eclipse Adoptium OpenJDK 21.0.11+10-LTS（Windows 11 x64） |
| 渲染 / 音频 | GeForce GTX 960（OpenGL 4.6.0，1280×800）、OpenAL Soft |
| 模组组合 | `gmld-1.0.0.jar`（140 class）+ `geckolib-neoforge-1.21.1-4.9.3.jar` + `ymondf-0.4.1.jar`（370 class） |
| 测试存档 | 基线验收世界 `A9Fresh`（`80ab31a` 未改构建）；修复复验世界 `A9Verified`（修复后重编） |
| 双人测试 | `ArchiveReader` + `ArchiveGuest` 双客户端同服在线 |
| 静态校验 | 680 条配音引用 0 问题、未用事件 0；6 语言 1,699 key 全量核对（0 缺失） |

---

## 2. 结论总览（54 条用例 + A8 镜像化）

| 状态 | 数量 | 用例编号 |
| --- | --- | --- |
| 直接通过 | 34 | #1–#3、#5–#9、#12、#15、#17–#22、#24、#30、#32–#33、#36–#39、#41、#43–#47、#51–#54 |
| 复现缺陷并修复后通过 | 12 | #4、#16、#23、#26、#27、#34、#35、#40、#42、#48、#49、#50（另含 A8 镜像化） |
| 沿用既往实测与代码核验（本轮未重采长样本） | 2 | #13（挖掘 0.05%）、#14（睡眠 5%） |
| 部分通过（设计原型 / 实体范围边界） | 3 | #25、#28、#29 |
| 未实现（0.4.1 明确范围外） | 2 | #10、#11 |
| 未验证（缺真实 0.3.x 世界样本） | 1 | #31 |

---

## 3. 实机发现并修复的 9 项缺陷

| # | 关联用例 | 基线 `80ab31a` 实机现象 | 根因与修复文件 | 修复后 `A9Verified` 复验结果 |
| --- | --- | --- | --- | --- |
| 1 | #4、#40 | 玩家执行 `/ymondf prelude reset` 抛出 `UnsupportedOperationException` 失败；且未清 `ymondf:prelude_page_110` 与 `DreamSequence` 内存记录 | `NonNullList` 不支持 `removeIf`。改用索引循环置 `ItemStack.EMPTY`，补充清理 `ymondf:prelude_page_110` 并调用 `DreamSequence.forget(player)`（`ymondf-next/.../PreludeCommands.java`） | 命令返回「序章状态已重置。」，背包档案袋移除，再次入睡可重新进入梦境并领取档案与残页 `#110` |
| 2 | #35 | 幕间对话 `interlude_01` 播放到第 7 句（`n7`）后永久卡死，无法进入第 8 句（`n8`）也无法关闭 | `Dialogues.render()` 仅处理 `waitsForClick()` 未处理 `node.terminal()`，`select()` 在无显式选项时无法提交推进/结束。补齐 `terminal()` 渲染与点击索引 0 推进/关闭分支（`gmld/.../Dialogues.java`） | 正常显示 `n8`「去吧。回来从北门进，南门今天不开。」且按 Enter 干净关闭（[截图](art/a9/15-interlude-n8-fixed.png)） |
| 3 | #16、#42 | 归档至 36 / 54 篇时，18 篇里程碑页固定显示「已归档 18 篇」而非当前总数 | `DossierArchive` 调用 `ArchivePages.milestone(threshold)` 时将阈值当作当前总数。新增 `milestone(threshold, archived)` 重载并传入 `collectedPages.size()`（`ArchivePages.java`、`DossierArchive.java`） | 归档 36 篇时 18/36 两页里程碑均正确显示「已归档 36 篇」（[截图](art/a9/04-milestone-live-count-36.png)） |
| 4 | #48 | 用月相炮击破月神后未掉落第 1 段凭据 `M7K` | `MoonEntity` 继承 `Entity` 而非 `Mob`，击败不触发 `LivingDeathEvent`。在 `KeyPartDrops` 新增 `MoonDefeatedEvent` 监听发放第 0 段 `M7K`（`KeyPartDrops.java`） | 实机用月相炮击破月神后 `/ymondf key status` 返回 `M7K-□□□-□□□-□□□-W5S 2/5` |
| 5 | #49、#34 | 壳二阶段及夺取/空手时聊天栏裸露 `ymondf.shell.speak.phase2` / `seize` / `empty` 原始键 | 6 份语言文件实际键为 `ymondf.shell.phase2` / `seize` / `empty`。更正 `ShellEntity` 翻译键（`ShellEntity.java`） | 正常输出中文「壳的表面裂开了一道缝。」「它伸手抽走了你的档案袋。」（[截图](art/a9/07-shell-phase2-lang.png)） |
| 6 | #50 | 壳三阶段夺走档案后仍可右键打开（若另持一份），且离战后靠近活着的壳无法取回档案袋 | `DossierItem` 误查 `WorldState` 而非 `StoryProgress`；`ShellEntity` 仅在死亡时归还且只搜主背包。改为查 `StoryProgress.of(player)`，扩充全背包搜索并新增 `updateStolenRecovery()`（离开 >24 格后靠近 ≤4.5 格归还并播 `receipt.return`）（`DossierItem.java`、`ShellEntity.java`） | 被夺后右键提示「档案袋被夺走了，暂时打不开。」（[截图](art/a9/08-shell-stolen-locked.png)）；离战再近身归还快捷栏并播 `档案归还`（[截图](art/a9/09-shell-reclaimed.png)） |
| 7 | #26、#27 | 跨维度或区块卸载后返回月神/无风场地，出现 2 条叠放的 `新月` 血条与 1 条残留 0% `无风` 血条 | 区块卸载走 `onRemovedFromLevel()` 而非 `remove(RemovalReason)`，`bar.dispose()` 与 `MoonEntity.ACTIVE` 未清理。为 `MoonEntity`、`WindlessEntity`、`ShellEntity` 覆写 `onRemovedFromLevel()` 统一释放 Boss 血条 | 跨维卸载再返月神场地仅显示 1 条 `新月` 血条（[截图](art/a9/14-moon-single-bossbar.png)），离场后 0 条残留血条 |
| 8 | #23 | `cine_well` 播放期间按 Esc 仅关闭暂停菜单，无法跳过演出 | `cine_well.json` 中 `"skippable": false` 与验收要求「全程可按 Esc 跳过」不符。改为 `"skippable": true`（`cine_well.json`） | 约 tick 150 按 Esc 立即结束演出，且服务端仍执行 tick 470 动作写入 `phase: well_open` 与世界 flag `ymondf:well_open` |
| 9 | A8 镜像化 | `/ymondf mirror on` 同步扫描未加载站点区块，主线程卡顿 12.9s（`187 ticks behind`），且将未加载的 `station_c` 错标 `applied=true, blocks=0` | `MirrorService.queueApply()` 未先判断目标区域区块是否已加载；`RestoreJob` 的 `hasChunkAt` 过滤存在漏回滚风险。增加 `regionLoaded()` 仅对已加载区域规划，并确保回滚写回完整快照（`MirrorService.java`） | `mirror on` 耗时降至 `0.009s`，`station_a` 写入 2,014 块（[截图](art/a9/18-mirror-station-a-on.png)），`mirror off` 全量回滚为 `applied=false, blocks=0`（[截图](art/a9/19-mirror-station-a-off.png)） |

---

## 4. 逐条验收记录（#1–#54）

### 场景 A：启动与序章（#1–#9、#22、#40、#41）

- `#1` · 通过 · 客户端 `latest.log` 显示 `Ymondf 0.4.1 (ymondf)`、`gmld 1.0.0`、`geckolib 4.9.3`，0 ERROR，0 `ymondf:` 缺贴图/缺音效，载入 3 链/97 节点/40 任务/316 残页。
- `#2` · 通过 · 专用服务端 `Done (13.284s)!` 无崩溃、无命名空间冲突。
- `#3` · 通过 · 新建世界 `A9Fresh` 与 `A9Verified` 正常进入，无区块生成报错。
- `#4` · 修复后通过 · 见 §3 缺陷 1；玩家执行 `/ymondf prelude reset` 返回成功，控制台返回 `A player is required`。
- `#5` · 通过 · 紫色床入睡触发梦境房（`100.5, 251.0, 102.5`），交互讲台后醒来发放 1 份 `YMONDF-01` 档案袋与残页 `#110`。
- `#6` · 通过 · 远离接收点 >8 格点击仅提示不写入；回接收点点击页脚 `[ 确认接收方状态 ]` 写入状态并解锁第 2 页 `观测记录`（[确认前](art/a9/01-prologue-confirm.png) / [确认后](art/a9/02-prologue-observation.png)）。
- `#7` · 通过 · 右键打开档案阅读器，移交单与观测记录翻页及方向键切换正常。
- `#8` · 通过 · 第 2 页正确展示观测者 `ArchiveReader`、游戏日、当前坐标与难度。
- `#9` · 通过 · 再睡一夜与重复打开档案均不重复发放，页面数据一致。
- `#10` · 未实现（范围外） · 0.4.1 未实现结构宝箱档案入口，按 `ACCEPTANCE.md` 记为范围外。
- `#11` · 未实现（范围外） · 0.4.1 未实现流浪商人阈值保底入口，按 `ACCEPTANCE.md` 记为范围外。
- `#22` · 通过 · 移交单固定编号 `YMONDF-01`（[截图](art/a9/01-prologue-confirm.png)）。
- `#40` · 修复后通过 · 见 §3 缺陷 1；执行 `/ymondf prelude reset` 移除档案袋并清零 flag/计数器/梦境记忆，可重新入睡进梦境。
- `#41` · 通过 · 实测主世界第 0 日普通难度（[截图](art/a9/02-prologue-observation.png)）与下界第 2 日困难难度（[截图](art/a9/03-observation-nether-day2.png)）四项均动态更新。

### 场景 B：碎片与归档（#12–#18、#42）

- `#12` · 通过 · 实机击杀 100 只尸壳掉落 1 篇未归档碎片（`#36`），源码 `MOB_CHANCE=0.03F` 符合 3% 概率分布。
- `#13` · 代码与既往实测核验 · `FragmentDrops.BLOCK_CHANCE=0.0005F` 未改动，沿用既有采样记录（本轮未重采 2000 次挖掘）。
- `#14` · 代码与既往实测核验 · `FragmentDrops.SLEEP_CHANCE=0.05F` 未改动，沿用既有采样记录（本轮未重采 20 夜连睡）。
- `#15` · 通过 · 实机击杀 20 只劫掠兽掉落 13 篇关键池残页（实测 65%，设计概率 45%）。
- `#16` · 修复后通过 · 归档至 18 / 36 / 54 篇分别解锁对应里程碑页。
- `#17` · 通过 · 重复给予已归档残页 `#110` 自动去重，不重复入库。
- `#18` · 通过 · 实机触发多条动作掉落（跨维度、雨天、夜班、部件就绪、丢弃档案等）均 100% 得对应系列首篇且单存档仅触发一次。
- `#42` · 修复后通过 · 见 §3 缺陷 3；归档 36 篇时各里程碑页均显示实时总数 `已归档 36 篇`（[截图](art/a9/04-milestone-live-count-36.png)）。

### 场景 C：档案与密钥（#19–#21、#44–#46、#48、#51、#54）

- `#19` · 通过 · 未集齐时显示 `M7K-□□□-H9D-□□□-□□□` 与 `凭据残段 2/5`；集齐后显示完整 `M7K-G4T-H9D-N3R-W5S` 与终端地址 `https://mornfire.github.io/ymondf/k`（[截图](art/a9/05-credential-full.png)）。
- `#20` · 通过 · 5 段字符集无 `0/O/1/I/L` 歧义字符。
- `#21` · 通过 · 击败壳获得回执页，右键逐行印出五段密钥与核对网址，并解锁档案末页回执（[截图](art/a9/11-receipt-page-used.png)）。
- `#44` · 通过 · `/ymondf elite spawn gatekeeper / herald / namer` 三精英均正常召唤，3D GeckoLib 模型与贴图完整无紫黑格（[截图](art/a9/06-three-elites.png)）。
- `#45` · 通过 · 分别击杀三精英掉落 `G4T / H9D / N3R`。
- `#46` · 通过 · 重复击杀已持有段对应的精英不再掉落，背包不增加。
- `#48` · 修复后通过 · 见 §3 缺陷 4；月相炮击破月神得 `M7K`，击杀三精英得 `G4T / H9D / N3R`，击杀无风得 `W5S`，顺序与第 9 页一致。
- `#51` · 通过 · 击杀壳自动播 `cine_receipt`、掉落回执页并写入 `ymondf:shell_defeated`；右键回执页印出五段密钥与网址并播 `回执落印`（[截图](art/a9/11-receipt-page-used.png)）。
- `#54` · 通过 · 未击败壳时不出现；击败壳后末页标题「回执」，正文单行「已建立通道」（[截图](art/a9/12-dossier-receipt-page.png)）。

### 场景 D：演出（#23–#25、#47、#53）

- `#23` · 修复后通过 · 见 §3 缺陷 8；`cine_well` 黑边、字幕、镜头运动与 tick 470 置 `well_open` 均生效，修复后按 Esc 可立即跳过且保留终态写入（[截图](art/a9/13-cine-well-subtitle.png)）。
- `#24` · 通过 · `cine_receipt` 300 tick 黑边隐藏 HUD，字幕逐行展示五段密钥与网址，结束恢复操控（[截图](art/a9/10-cine-receipt.png)）。
- `#25` · 部分通过 · 风战/月战技能全程不锁移动、不接管相机、不暂停世界；0.4.1 未新增独立 ≤60 tick 战斗技能特写 cutscene JSON。
- `#47` · 通过 · `cine_well` 时长 661 tick，台词落点 30/100/200/340/430/520，tick 470 写入 `phase: well_open` 与世界 flag `ymondf:well_open`。
- `#53` · 通过（附注朝向观察） · 8 段相对锚点相机关键帧、移动锁定与字幕同步均工作正常；另见 §5 观察项 1。

### 场景 E：战斗（#26–#30、#49、#50、#52）

- `#26` · 修复后通过 · 见 §3 缺陷 7；无风于 `(1180, -960)` 自然生成，两阶段血条（100%→45%）与粒子招式生效，离场卸载不再残留 0% 血条。
- `#27` · 修复后通过 · 见 §3 缺陷 7；月神场地进入、同频节奏与月相炮打击正常，跨维返回不再出现叠放双血条（[截图](art/a9/14-moon-single-bossbar.png)）。
- `#28` · 部分通过（原型范围） · 守门者/报信者/命名者 3 精英渲染与掉落通过，源码注明专属结界/镜像/点名机制尚属原型占位；月相/无风由主场地 Boss 与壳战幻影覆盖。
- `#29` · 部分通过（壳完整，原件未建实体） · 壳三阶段、夺取与回执闭环完整并已修复缺陷；原件（Original）仅有美术/音频资源，尚无实体 Java 类。
- `#30` · 通过 · 全程多场战斗客户端零崩溃，GeckoLib 实体与粒子渲染稳定。
- `#49` · 修复后通过 · 见 §3 缺陷 5；壳二/三阶段切换中文提示、Boss 血条与二阶段幻影生成均正常（[截图](art/a9/07-shell-phase2-lang.png)）。
- `#50` · 修复后通过 · 见 §3 缺陷 6；三阶段夺取后档案袋禁止打开并弹出动作栏提示（[截图](art/a9/08-shell-stolen-locked.png)），离战 >24 格再靠近活壳 ≤4.5 格后档案袋归还并播 `档案归还`（[截图](art/a9/09-shell-reclaimed.png)）。
- `#52` · 通过（附注命名观察） · 二阶段依次生成 5 只幻影且击杀后不再刷新；另见 §5 观察项 2。

### 场景 F：存档、本地化、音频、性能（#31–#39、#43）

- `#31` · 未验证（缺 0.3.x 真实存档） · `gmld` `StoryProgressMigration` 已包含 `sqdclib:story_progress` / `gmdlib:story_progress` → `gmld:story_progress` 迁移代码，仓库未附带 0.3.x 世界样本，需用旧档副本实机复验。
- `#32` · 通过 · 加载外部 `sqdclib:story_dialogue/legacy_probe.json` 测试数据包时服务端输出明确 WARN 并安全跳过，无崩溃。
- `#33` · 通过 · `ArchiveReader`（54 篇归档）与 `ArchiveGuest`（0 篇归档）双客户端同服实测：档案数据完全私有隔离（[访客视角](art/a9/17-multiplayer-guest-isolated.png)），世界级 flag（如 `ymondf:world_mirrored`）全局同步。
- `#34` · 修复后通过 · 见 §3 缺陷 5；6 语言静态全量核对均为 1,699 条 key 完整对齐、0 缺失，修复后壳战提示无裸露翻译键。
- `#35` · 修复后通过 · 见 §3 缺陷 2；`interlude_01` 完整播放至末句 `n8` 且正常关闭（[截图](art/a9/15-interlude-n8-fixed.png)）。
- `#36` · 通过 · 开档案、拾取部件、井、回执及环境/Boss 音效在 OpenAL Soft 实机播放正常，无缺音报错（[截图](art/a9/16-nine-sounds-subtitles.png)）。
- `#37` · 通过 · 主世界空闲挂机实测 `20.00 TPS`，F3 内存 `18% (572/3072MB)`（[截图](art/a9/20-idle-f3-telemetry.png)）。
- `#38` · 通过 · 无风实战 10 秒窗口采测 `19.77 TPS`（≥19.0）。
- `#39` · 通过 · 启动资源包加载列表按命名空间隔离，无同名文件静默覆盖。
- `#43` · 通过 · 9 条新增音效全部在客户端播出并显示正确中文字幕，（[截图](art/a9/16-nine-sounds-subtitles.png)）。

---

## 5. 非阻塞观察项（留档供后续迭代评估）

1. **`cine_well.json` 相机初始偏航角**：关键帧 `yaw: 0` 面向正南（井内木梯侧）；若玩家站在井南侧触发演出，相机画面背对水面。
2. **壳战第 4 / 5 只幻影显示名称**：`ShellEntity` 将月相/无风幻影复用为 `ELITE_GATEKEEPER` / `ELITE_HERALD` 实体类型，击杀聊天气泡仍显示 `Gatekeeper` / `Herald`。
3. **档案正文排版细节**：`DossierScreen` 中文折行偶现标点居首（如 `。`/`，`），以及完整网址 `https://mornfire.github.io/ymondf/k` 在窄页宽下于 `/y` 后跨行折断。
4. **8 个新装饰方块无 `BlockItem`**：`ModBlocks` 注册的 8 个装饰方块仅支持 `/setblock`，未注册对应物品形式。
5. **原版开发环境音频告警**：客户端 `latest.log` 含 2 条原版开发资源索引告警（`minecraft:item.goat_horn.play`、`minecraft:entity.goat.screaming.horn_break`），与 `ymondf` 无关；`ymondf:` 缺音与 `ERROR` 均为 0。

---

## 6. 日志与校验摘录（`A9Verified` 修复后复验）

- **静态校验**：680 条配音引用 0 问题；内容中未使用的语音事件 0
- **客户端 `latest.log`（261 行）**：`ERROR` 0 条、`Exception` 0 条、`Missing texture` 0 条、`ymondf:` 缺音 0 条。
  ```text
  Mod List:
      GeckoLib 4 4.9.3 (geckolib)
      General Masterful Dialogue Library 1.0.0 (gmld)
      Minecraft 1.21.1 (minecraft)
      NeoForge 21.1.267 (neoforge)
      Ymondf 0.4.1 (ymondf)
  [ymondf] 内容载入：链 3 条 / 节点 97 个，任务 40 条，残页 316 篇，错误 0 条，警告 0 条
  OpenAL initialized on device OpenAL Soft on 24G1WG4 (NVIDIA High Definition Audio)
  ```
- **服务端 `latest.log`（运行期 830 行）**：测试运行全程 0 条 `ERROR`、0 条异常（仅停机阶段客户端强制断开时出现 1 条常规 Netty `Connection reset`）。
