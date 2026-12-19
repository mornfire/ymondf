# A9 实机验收 Runbook

> 本文件给能开真实客户端的人（负责人）。代码侧能编能打包，**但 0.4.1 还没在真实客户端里跑过全流程**，A9 只认这一轮实机结果。

## 一、准备

1. 客户端：Minecraft **1.21.1**，装 **NeoForge 21.1.267**（与 `gradle.properties` 一致）。
2. 把下面三个 jar 放进 `mods/`：
   - `ymondf-next/build/libs/ymondf-0.4.1.jar`（本仓库构建产物）
   - `gmld/build/libs/gmld-1.0.0.jar`
   - GeckoLib **4.9.3**（`geckolib-neoforge-1.21.1-4.9.3.jar`，仓库 `ymondf-next/libs/` 有一份）
3. 新建存档，难度 ≥ 普通，关闭「允许作弊」也可以，但验收命令需要作弊权限（`/ymondf` 均要求权限 2）。

## 二、启动自检（进游戏前）

- 日志里应有 `gmld` 与 `ymondf` 两个 mod 的加载行；无 `Missing or unsupported mandatory dependencies`。
- `logs/latest.log` 搜索 `ERROR` 与 `Missing texture`：必须为 0；已知可忽略的只有 NeoForge 自身的 optional 警告。
- 控制台执行 `/ymondf mirror status` 与 `/ymondf key status`，应返回文本而不是「未知命令」。

## 三、按 ACCEPTANCE.md 走

`docs/ACCEPTANCE.md` 共 9 组 53 条（A 启动/B 序章/C 档案/D 密钥/E 战斗/F 演出/G 镜像/H 本地化/I 性能）。建议顺序：

1. **A、B 组**先跑，确认新档能进、序章能拿档案袋、`/ymondf prelude reset` 能重来（用例 40）。
2. **C、D 组**：动态观测页（41）、里程碑页 18/36/54（42）、五段密钥拼装与回执页（19–22、45、51）。
3. **E、F 组**：月神/无风既有战、`/ymondf elite spawn`（44）、`/ymondf shell spawn`（49–52）。
4. **G 组**：双人开世界 flag `ymondf:world_mirrored`，核对三处站点与井底镜像、`/ymondf mirror restore` 回滚（26–33）。
5. **H、I 组**：六语言各切一遍、9 条新音效、挂机 TPS。

## 四、记录方式

每条用例把「待测」改成「通过 / 失败 / 阻塞」，失败按 ACCEPTANCE 末尾的模板开 issue（场景、坐标、复现、期望、实际、日志行号、截图）。日志与截图直接贴到 issue，不要只写「有 bug」。

## 五、判定

- A–F 组全通过 = 序章到壳战闭环可交付，可发 0.4.1。
- G 组通过 = 第三幕镜像化可交付。
- I 组 TPS < 19 = 先看实体数量与区块加载，再决定是否发版。

## 六、本 Runbook 之外

- 手柄、多人跨维度、旧存档迁移（0.3.x → 0.4.1）不在 53 条内，单独排期。

---

## 静态内容校验（每次提交前）

```bash
```

它检查：演出/对话/任务里引用的 `ymondf:` 音效都在 sounds.json、每条配音都有 ogg 与声音事件、每句 `ymondf.*` 文案键都在 zh_cn、演出时间轴有序且不超出 duration。0 问题退出码 0。

---

## 附录：专用服务端冒烟（服务端侧用例，本轮已跑）

客户端不可用时的降级验证：用 NeoForge 21.1.267 专用服务端加载 `ymondf-0.4.1.jar`，通过 RCON 执行命令、检查实体数据与方块写入。

准备（本地临时目录，不入库）：

1. 下载 1.21.1 `server.jar` 与 `neoforge-installer.jar`（21.1.267）；
2. 安装器需在线下载 libraries，可用 Python 预先拉取 `install_profile.json`/version json 里的全部 artifact 到 `libraries/`（校验 sha1）后再运行安装器；
3. `eula=true`；`server.properties` 设 `online-mode=false`、`enable-rcon=true`、`rcon.password=devpass`、`rcon.port=25575`；
4. `mods/` 放 geckolib、`gmld-1.0.0.jar`、`ymondf-0.4.1.jar`；启动
   `java -Xmx3G @user_jvm_args.txt @libraries/net/neoforged/neoforge/21.1.267/win_args.txt nogui`。

本轮结果：

- 启动干净（`Done (8.541s)!`），无 cutscene/资源载入错误；
- `ymondf mirror status` 列出 5 个区域（station_a/b/c、well、passage），`ymondf mirror on` -> 写入 1221/552/359 块，`ymondf mirror off` -> 全部回滚为 `applied=false`、`blocks=0`；
- `summon ymondf:elite_gatekeeper` / `elite_herald` / `elite_namer` / `shell` 均成功；壳实体数据含 `Health: 500.0f`、`Armor: 10.0`、`Stage: 0`、`Stolen: {}`；
- `setblock` 八个装饰方块（`passage_socket`、`station_inlay_mirrored`、`well_socket` 等）均成功；
- `/ymondf elite spawn` 与 `/ymondf key status` 需要玩家（控制台返回 "A player is required"），属预期。

未覆盖：客户端渲染、交互面板、声音实际播放、界面与光效——按 [A9 客户端验收执行包](A9-CLIENT.md) 的六个场景录制验收，回传「编号·通过/失败·时间戳·证据」。

## 幕间现场（0.4.2）

1. 控制台 `ymondf interlude status` → 首次应为 `未定位…已放置=false，助祭=0`。
2. 控制台 `ymondf interlude place` → 报出 O 与记录室/走廊最小角；再 `status` → `已放置=true，助祭=3`。
3. 验证结构落位（可选）：`execute in minecraft:overworld if entity @e[type=ymondf:acolyte_qi]` 等；以 `status` 的助祭=3 为准。
4. 玩家实机：走到 (500, -420) 附近 → 提示出现、三助祭就位；依次靠近记录台/廊口/廊尾 → 各自动触发 6 节点演出，结束后旗标置位、再靠近不重复。
5. 容错：`kill @e[type=ymondf:acolyte_qi]` 后等约 5 秒（100 tick）→ `status` 助祭回到 3；已放置的房屋不受影响。
