# Doll Universe · 娃娃宇宙

Minecraft Java 1.21.1 · NeoForge 21.1.268 · GeckoLib 4.9.6 · Java 21

[CurseForge 正式版 / Downloads](https://www.curseforge.com/minecraft/mc-mods/bang-dream-doll-universe) · [授权说明 / Licensing](NOTICE.md)

带着妈妈犬、宝宝犬、天素罗和天素罗宝宝一起冒险。首次进入世界会收到《娃娃手册》，右键查看照料方法和图示配方。试试手拿薯片靠近野生天素罗，或给宝宝犬准备一瓶瓶瓶奶。

## 从 1.2.0 开始二次开发

1. 安装 JDK 21，下载并解压本仓库源码。
2. 从 [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib/files) 下载适用于 Minecraft 1.21.1 的 NeoForge 4.9.6 版，放到工程根目录下的 `libs/geckolib-neoforge-1.21.1-4.9.6.jar`。也可使用 `-PgeckoJar=路径` 指定文件。
3. Windows PowerShell 运行 `.\gradlew.bat build`，macOS / Linux 运行 `sh gradlew build`。首次构建需联网。成品在 `build/libs/`。用 `runClient` 替换 `build` 可启动开发客户端。

## 找到你的第一处修改

| 想改什么 | 路径 |
| --- | --- |
| 行为和互动 | `src/main/java/com/oceancat/dolluniverse/` 下的 MamaAnon、BabyAnon、Tensura、BabyTensura |
| 模型、动画、贴图 | `src/main/resources/assets/dolluniverse/` 下的 geo、animations、textures |
| 语音和对应事件 | 同目录下的 sounds 和 sounds.json |
| 配方、掉落和自然生成 | `src/main/resources/data/dolluniverse/` |

## Build in English

Install JDK 21 and put the NeoForge 1.21.1 build of GeckoLib 4.9.6 in `libs/geckolib-neoforge-1.21.1-4.9.6.jar`. Run `gradlew.bat build` on Windows or `sh gradlew build` on Linux/macOS. Find the mod in `build/libs/`. See [NOTICE.md](NOTICE.md) before redistributing assets or audio.

Unofficial fan project by OceanCat. Not affiliated with the original rights holders.
