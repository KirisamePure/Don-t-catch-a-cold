# Don't Catch a Cold

Minecraft 1.21.10 的 Fabric 模组：下雨时镜头会沾上雨滴，打把伞就好多了。

## 功能

- **镜头雨滴**：雨天和雷雨时，镜头上会出现折射画面的雨滴，雷雨时更密。躲进室内后雨滴会逐渐变干；不下雨的生物群系（沙漠、雪地）和水下没有效果。
- **眼睛进水**：不打伞淋雨时，第一人称视角会时不时猛地偏一下并变模糊，眨一下眼后恢复清晰，雷雨时更频繁。打伞时不会出现。
- **雨伞**：16 种原版染料颜色，外加透明伞和彩虹伞（名字是滚动的彩虹色），位于创造模式“工具与实用物品”标签页。
  - 切换到伞时播放开伞动画，单手持握，主手、副手均可。
  - 第一人称下伞面会挡住视野上方的一部分，淋雨时伞沿会滴水。
  - 打伞时镜头雨滴大幅减少，但仍会有一点点。
- **[Crawl](https://github.com/fewizz/crawl) 联动**（可选）：打伞时不能趴下，物品栏上方会提示“我不应该在打伞的时候趴下”。头顶空间不足时仍会被迫爬行，以免卡住。

## 设置

安装了 [Mod Menu](https://modrinth.com/mod/modmenu) 时可在模组列表中打开设置，也可以输入客户端命令 `/dontcatchacold`，或直接编辑 `config/dontcatchacold.json`。

- **创造模式下禁用镜头雨滴**（`disableLensRainInCreative`，默认开启）：眼睛进水的效果也会一并禁用

## 合成

```
羊毛 羊毛 羊毛
     铁锭
     木棍
```

伞的颜色与羊毛相同，也可以用染料给已有的伞重新染色。把羊毛换成玻璃板可以做出透明伞；任意染色伞加红、黄、绿、蓝四种染料可以做出彩虹伞。

## 安装

需要 Fabric Loader 和 Fabric API，客户端与服务端都要安装。

## 开发

需要 Java 21。

- `./gradlew build`：构建，产物在 `build/libs`
- `./gradlew runClientGameTest`：在真实客户端中测试，截图在 `build/run/clientGameTest/screenshots`
- `python3 scripts/generate_assets.py`：重新生成贴图、配方、语言等文件（需要 Pillow）
