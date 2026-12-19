# Ymondf 0.4.2 发布说明

发布：2026-12-18 ｜ Minecraft 1.21.1 / NeoForge 21.1.267 ｜ 前置：GMLD 1.0.0+、GeckoLib 4.7+

## 文件

| 文件 | 大小 | SHA-256 |
|---|---|---|
| `ymondf-0.4.2.jar` | 714,062,136 B | `e12a70fe5dd6c27bd9f9ba6fce6e9ab03156ba9d5d26c2bcd70f7d0304450bec` |
| `gmld-1.0.0.jar` | 1,379,614 B | `dbc7b7046c90baa0224d9babb37c37b1f374f38635239551c271408696ad9dbc` |

## 亮点

- **幕间《从无风到原件》十二卷**：5,366 行，从井口的四十年、第一份移交、无风的季节、壳的草稿、走廊人的自述，一路到原件的最后一句。无风战落幕后通过 `interlude_11` 取得铁皮箱，此后可随时用 `/ymondf tape` 审听。
- **六种语言**：`zh_cn`、`en_us`、`ja_jp`、`ko_kr`、`zh_tw`、`zh_hk`，每条台词在六种语言下各有一份语音（共 32,196 条）；客户端按游戏语言自动播放对应版本，残页试听与自动连播同步切换。
- **审听带界面**：选卷、选行、播放/暂停、自动连播与跨卷续播、字幕，以及按卷循环的 12 段配乐。
- **幕间残页 120 篇（#317–436）**：每篇挂在一条带子行上；打开时页脚显示「带 V-LLL · 按 T 试听」，按 T 播放/停止对应带子行。
- **幕间现场**：主世界 `(500, −420)` 附近自动出现记录室与走廊，三助祭（启、录、封）各演一段带原声的短演出；`/ymondf interlude place|status` 可强制放置与查看状态。
- **回响**：收齐 120 篇幕间残页并听完卷十二后，回到幕间现场触发 10 节点收尾演出 `interlude_echo`。
- **三助祭与命名者二形态**：`acolyte_qi` / `acolyte_lu` / `acolyte_feng` 与 `elite_namer_second` 实体；`/ymondf acolyte spawn qi|lu|feng|all`、`/ymondf elite spawn namer_second`。
- **修复**：重新构建 GMLD 1.0.0，修复客户端启动时 `CameraMixin` 缺少 `@Mixin` 注解导致的崩溃（此前只验证了专服，未覆盖客户端）。

## 兼容性

- 0.4.1 的存档可直接用于 0.4.2（仅新增数据，无破坏性变更）。
- 请使用本页附带的 GMLD 1.0.0（旧构建的客户端 Mixin 注解有误）。
- 与 Sodium、Iris 等渲染/优化模组共用时，请确保 NeoForge 与 GeckoLib 版本匹配。

## 安装

1. Minecraft 1.21.1 + NeoForge 21.1.267；
2. 将 `ymondf-0.4.2.jar`、`gmld-1.0.0.jar` 与 GeckoLib 4.9.3 放入 `mods/`；
3. 启动游戏。

## 已知问题与复验

- 0.4.1 的 54 条用例已实机验收（见 `docs/A9-REPORT.md`）；0.4.2 新增的幕间与六语言用例（#55–#75）已做数据、编译与专用服务端校验，画面/声音/手感类条目仍建议按 `docs/ACCEPTANCE.md` 的 J、K 节与 `docs/A9-CLIENT.md` 的 G、H 场景实机过一遍。
- 六语言译文按各卷术语表对齐；发现不一致欢迎在 issues 指出。

## 许可

- 代码：MIT（`LICENSE-MIT`）
- 美术、音频、文案与数据：CC BY-NC-SA 4.0（`LICENSE-ASSETS`）
- 第三方依赖保留各自许可。

## 致谢

NeoForge、GeckoLib，以及所有为 0.4.x 提供反馈与实机验证的朋友。
