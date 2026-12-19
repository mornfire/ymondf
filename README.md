# Ymondf

Ymondf 是一个面向 Minecraft 1.21.1（NeoForge）的叙事冒险模组。故事发生在一座谷地里：井、档案、残页、三处核对点，以及一套「为不该被记录之事留档」的体系。玩家在序章之后陆续完成三次核对，最后在井边与幕间《从无风到原件》的十二卷录音带相遇。

本版为 **0.4.2**，是十部结构中的第一质点「Yesod」。主线流程约 10–12 小时。

## 内容一览

- **序章**：信件、梦境、档案袋、三座观测站、理智与暗影。
- **第一至第三幕**：三处核对点、五段密钥（M7K / G4T / H9D / N3R / W5S）、井中月、镜像化世界。
- **战斗**：首领月神（多阶段）、无风（多阶段）、壳（三阶段）；精英守门者、报信者、命名者；壳战二阶段与回执页。
- **档案**：会自行增补的档案袋（动态观测页、18/36/54 篇里程碑、凭据页、回执页）；436 篇残页。
- **幕间《从无风到原件》**：十二卷 5,366 行录音带；`/ymondf tape` 审听带界面（选卷、选行、播放/暂停、自动连播与跨卷续播、字幕、按卷循环配乐 12 段）；120 篇幕间残页（#317–436），打开时可试听对应带子行；幕间现场（记录室 + 走廊 + 三助祭）；收齐 120 篇幕间残页后触发收尾演出「回响」；三助祭与命名者二形态实体。
- **六种语言**：zh_cn、zh_tw、zh_hk、ja_jp、ko_kr、en_us；幕间十二卷 5,366 行台词在六种语言下各有一套语音（共 32,196 条）。

## 环境

| 项 | 要求 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.267（声明范围 `[21.1.219,)`） |
| Java | 21 |
| 前置 | GMLD 1.0.0+（发布页附件提供）；GeckoLib 4.7+（4.9.3 验证通过） |

## 安装

1. 安装 Minecraft 1.21.1 与 NeoForge 21.1.267；
2. 将 `ymondf-0.4.2.jar`、`gmld-1.0.0.jar` 与 GeckoLib 放入 `mods/`；
3. 启动游戏。

## 常用命令

- `/ymondf tape open|list` — 打开审听带 / 列出十二卷；
- `/ymondf interlude place|status` — 放置幕间现场 / 查看现场状态；
- `/ymondf prelude reset` — 重置序章（权限 2）；
- `/ymondf mirror on|off|status|apply|restore` — 第三幕镜像化；
- `/ymondf key status|grant` — 密钥部件（`grant` 需权限 2）；
- `/ymondf acolyte spawn qi|lu|feng|all`、`/ymondf elite spawn <name>` — 调试/验收用。

## 仓库结构

```
ymondf-next/   主模组（core / content / sim / mc / client 五层）
gmld/          前置库 GMLD 1.0.0（故事状态、任务、对话、演出、配乐）
docs/          设计文档 01–12、验收与发布说明、截图
tools/         离线构建链（JDK 21 即可构建，不需要联网）
```

构建见 [BUILDING.md](BUILDING.md)；发布说明见 [docs/RELEASE-0.4.2.md](docs/RELEASE-0.4.2.md)。

## 许可

- 代码（Java 与构建脚本）：**MIT**，见 [LICENSE-MIT](LICENSE-MIT)；
- 美术、音频、文案与数据（`ymondf-next/src/main/resources/**`、`docs/**` 等）：**CC BY-NC-SA 4.0**，见 [LICENSE-ASSETS](LICENSE-ASSETS)；
- 第三方依赖保留各自许可；总览见 [LICENSE](LICENSE)。

## 作者

- Ymondf：Mornfrost Office
- GMLD：Mornfrost Office

网站：<https://www.mornfrost.cn> ｜ 仓库：<https://github.com/mornfire/ymondf>
