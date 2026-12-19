# General Masterful Dialogue Library（GMLD）

GMLD 是一个面向 Minecraft 1.21.1（NeoForge）的叙事基础库，把冒险模组里反复要写的几件事抽成一套前置依赖：持久故事状态、任务、节点对话、过场演出与配乐。各模块彼此解耦，可以只用其中一两个；没有第三方内容模组依赖，全部基于 NeoForge 官方 API。

- 版本：1.0.0
- 环境：Minecraft 1.21.1 ／ NeoForge 21.1.219+ ／ Java 21
- 作者：Mornfrost Office
- 许可：MIT

## 模块

- **storystate**：旗标、计数器、字符串、阶段；按玩家与按世界作用域持久化；条件表达式支持 `flag`、`quest`、`counter`、`phase`、`string`、`not`、`all`、`any`；旧命名空间存档（`sqdclib`、`gmdlib`）在加载时自动迁移到 `gmld`。
- **quest**：数据驱动的任务定义、任务链依赖与完成动作。
- **dialogue**：节点式对话（说话人、文本、语音、选项、文本输入、自动播放、条件与动作），服务端驱动状态、客户端渲染界面。
- **cutscene**：镜头关键帧（位置、朝向、FOV、缓动、注视点，可相对玩家锚点）、时间线事件（字幕、语音、音效、淡入淡出、动作、QTE、占位、视频），支持跳过与回看。
- **music**：服务端驱动的背景音乐起停。

## 数据

- 数据包路径：`data/<namespace>/gmld/story_chain/`、`story_quest/`、`story_dialogue/`、`story_cutscene/`。
- 对话与过场为 JSON，字段与示例见源码 `gmld/src/main/java/com/mornfire/gmld/` 下各模块定义。

## 构建

```bash
./gradlew build
```

或在主仓库使用离线构建链：`tools/build.ps1 -Project gmld -Package`（见仓库根 `BUILDING.md`）。

## 许可

MIT，见 `LICENSE`。
