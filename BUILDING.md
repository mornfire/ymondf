# 构建说明（离线）

本仓库自带离线构建链：只需要 **JDK 21**（`javac`、`jar`、`java` 在 PATH 中），不需要联网，也不需要 Gradle。`tools/build.ps1` 会编译 GMLD 与 Ymondf 两个工程并打出成品 jar。

## 一、构建

```powershell
# 全部构建（gmld + ymondf-next），并打包
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\build.ps1 -Project all -Package

# 只构建某一个
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\build.ps1 -Project gmld -Package
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\build.ps1 -Project ymondf-next -Package
```

产物：

- `gmld/build/libs/gmld-1.0.0.jar`
- `ymondf-next/build/libs/ymondf-0.4.2.jar`

`-Project ymondf-next` 不打包时只编译到 `ymondf-next/build/classes`；`-Clean` 会先清掉中间目录与旧 `build/`。脚本会按 `gradle.properties` 填充 `META-INF/neoforge.mods.toml` 的占位符。

## 二、目录

```
tools/
  build.ps1            构建入口
  libs/mc/             106 个 Minecraft / NeoForge / 第三方 jar（编译期依赖）
  libs/loader/         FML 加载器 jar（事件总线、AT、coremods 等）
  libs/extra/          编译桩所需的 annotations / ASM
  mixin-stubs/         Mixin / Inject / At / CallbackInfo 的编译桩（@Mixin 必须是 CLASS 保留）
  jcodec-stubs/        视频解码用到的 jcodec 类编译桩
  at/ApplyAT.java      把两个工程 META-INF/accesstransformer.cfg 应用到 MC jar
  bin/                 ffmpeg / ffprobe（仅素材处理时使用，不参与构建）
```

`ymondf-next/libs/` 放本地依赖 jar：`gmld-1.0.0.jar` 与 `geckolib-neoforge-1.21.1-4.9.3.jar`，不打进成品包，运行时由 `mods/` 提供。

构建期间会在仓库根生成 `.tmp/`（编译中间产物、AT 处理后的 MC jar、stub class 等），可随时删除。

## 三、运行

1. 安装 Minecraft 1.21.1 与 NeoForge 21.1.267（客户端或专用服务端均可）；
2. 把 `ymondf-next/build/libs/ymondf-0.4.2.jar`、`gmld/build/libs/gmld-1.0.0.jar` 与 GeckoLib（4.9.3）放进 `mods/`；
3. 启动游戏。可用 `ymondf-next/run/` 与 `ymondf-next/run-server/` 作为运行目录（若使用 Gradle 方式）。

专服验证：`server.properties` 里 `online-mode=false`，`enable-rcon=true`，`rcon.port=25575`，`rcon.password=...`；启动后可用 RCON 执行 `/ymondf ...` 子命令（`/ymondf prelude reset`、`/ymondf key grant` 等需要玩家或权限 2）。

## 四、常见问题

- **中文乱码**：源码必须 `-encoding UTF-8`；脚本生成的清单文件必须是无 BOM 的 UTF-8。
- **`CameraMixin is missing an @Mixin annotation`**：`tools/mixin-stubs` 里 `Mixin` 注解必须是 `RetentionPolicy.CLASS`；改完桩后删 `.tmp/stubs` 重新构建两个 jar。
- **`CommandContext` / 类型找不到**：检查 `tools/libs/mc` 是否齐全；`build.ps1 -Clean` 重来。
- **访问转换失败**：`tools/at/ApplyAT.java` 需要 `tools/libs/extra` 的 ASM；AT 配置里方法名与描述符之间不能有空格。
- **构建很慢**：打包大 jar 时 Windows 杀毒扫描会拖慢 `jar` 步骤，耐心等待或加排除目录即可。
- **服务端无客户端类报错**：服务端不会加载 `client` 包；涉及 `CameraMixin` 的类只用于客户端。

## 五、验证

- 静态内容检查：`ymondf-next/src/main/resources/data/ymondf/` 下数据包随 jar 打包，可用游戏内命令（`/reload`、`/ymondf ...`）与专用服务端日志核对；
- 验收清单：`docs/ACCEPTANCE.md`、`docs/A9-CLIENT.md`、`docs/A9-RUNBOOK.md`。
