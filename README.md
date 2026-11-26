# PinkHighland 庄园 · 空间藏馆

一座英国鼎盛时期风格的庄园，搬进 PICO OS 6 的空间里。

- **共享空间（多窗口）**：大厅邀请函、藏馆手册（33 件藏品）、AI 管家、纪念卡、参观指南几扇窗排在你身边；带「3D」标记的藏品可以「拿在手里看」：器物出现在大厅窗口正中、浮在窗前，换一件就在同一个位置换。
- **独占空间（全沉浸）**：走进庄园的六处厅室（前院、大厅、螺旋楼梯厅、长廊画廊、书房与制表室、地下工坊），共 31 个可以走到的 360° 站点；厅室主站点面前有一圈胡桃木展台陈列真 3D 器物；每层有一支从房间里传来的空间音频弦乐。

参赛：PICO Space Program 2026 · Spatial 空间应用赛道（Android Spatial SDK）。

## 体验

| 怎么做 | 操作 |
| --- | --- |
| 点选 | 手柄射线对准、扣扳机；或裸手捏合 |
| 走进庄园 | 大厅窗口 →「走进庄园」，其他窗口自动收起 |
| 走动 | 点地上的金色光圈 / 悬浮金菱形；或导览板「上一处 / 下一处」 |
| 换厅室 | 导览板上的厅室按钮 |
| 转向 | 转头；坐着体验时用导览板「左转 / 右转」（每次 45°） |
| 看器物来历 | 点展台上的器物，上方出现介绍牌 |
| 拿在手里看 | 藏馆手册 → 选带「3D」的藏品 →「拿在手里看」：出现在大厅正中；拖动旋转、双手缩放、复位、放回去 |
| 问管家 | 问一件藏品是什么、怎么看、在哪一层；能直接「带我去」那一层 |
| 纪念卡 | 选藏品、写手记、署名，存进相册（图片 / PinkHighland） |

不需要账号，不需要网络。

## 构建

环境：JDK 17–21、Android SDK（compileSdk 35）、Gradle 8.13（仓库自带 wrapper）。PICO Spatial SDK 6.2.8 从字节跳动 Maven（`https://artifact.bytedance.com/repository/Volcengine`）自动下载。

```bash
./gradlew :app:assembleDebug        # 调试包
./gradlew :app:assembleRelease      # 发布包（有 .secrets/keystore.properties 时用发布签名，否则用 debug 签名）
```

在 PICO 模拟器或 PICO OS 6 设备上安装运行：

```bash
npm install -g @picoxr/pico-cli
pico-cli emulator install && pico-cli emulator create && pico-cli emulator start
pico-cli app install app/build/outputs/apk/release/app-release.apk
pico-cli app launch com.pinkhighland.manor
```

## 代码结构

```
app/src/main/java/com/pinkhighland/manor/
  Main.kt                 容器声明：大厅（默认窗口）、手册、管家、纪念卡、指南、庄园 Stage；窗口摆放规则
  data/ManorData.kt       藏品与站点数据（assets/collection.json、assets/stops.json）
  data/Butler.kt          AI 管家离线讲解：只按馆方资料回答，不编造
  data/Keepsake.kt        纪念卡绘制（1200×1600，云展厅 card-v2 版式）与存相册
  ui/HallPage.kt          大厅：邀请函与入口
  ui/HandbookWindow.kt    藏馆手册：楼层筛选、图文详情、拿在手里看 / 问管家 / 做纪念卡
  ui/RelicViewer.kt       拿在手里看：大厅窗口正中的 3D 陈列台（拖动旋转、双手缩放、自转、复位、影棚光）
  ui/ButlerWindow.kt      AI 管家
  ui/KeepsakeWindow.kt    纪念卡
  ui/GuideWindow.kt       参观指南与致谢
  stage/ManorStage.kt     庄园：全景、站点光圈与悬浮金菱形、展台、介绍牌、导览板、转向、空间音频
  stage/Panorama.kt       全景球网格、脚下家徽、站点光圈与金菱形
  ecs/Spin.kt             展品慢转系统
tools/
  panorama.mjs            从网页版庄园渲染 360° 等距柱状全景（立方体六面 → equirect）
  plan-walk.mjs           用网页版碰撞数据规划 31 个可站立的站点
  dump-collection.mjs     导出藏馆手册的藏品清单
  convert-glb.mjs         网页压缩 GLB（meshopt / 量化 / WebP）→ 普通 glTF
  tripo.mjs / tripo-fetch.mjs  调用 Tripo 3D v3 接口生成古董模型（密钥放 .secrets/tripo.key）
  optimize-relic.mjs      模型压成两档：体积窗口 60k 面 2K 贴图、沉浸展台 16k 面 1K 贴图
  make-icon.mjs           App 图标（3D 图标四层 + 1024 JPG）
  qa.sh / soak.sh         全功能回归测试 / 30 分钟稳定性测试（pico-cli interact 驱动）
```

## 二次开发

- 换藏品：改 `assets/collection.json`（照片放 `assets/works/`，模型放 `assets/models/` 与 `assets/models-lite/`）。
- 加站点：在网页版庄园里重新跑 `tools/plan-walk.mjs` 与 `tools/panorama.mjs`，或直接往 `assets/stops.json` 加一项并放一张 4096×2048 全景到 `assets/pano/`。
- 管家的回答规则在 `data/Butler.kt`。

## 素材来源与许可

代码：MIT（见 LICENSE）。素材另有来源，详见 App 内「参观指南与致谢」：

- 庄园场景与全景：PinkHighland 原创（网页版庄园云参观渲染）；部分家具陈设模型由 Lux3D 生成。
- 9 件 3D 古董：Tripo AI v3.1 生成（PinkHighland 账号）。
- 创始人 Helbron Cedner 的作品照片与 3D 件：作者本人所有。
- 参照藏画：芝加哥艺术博物馆、克利夫兰艺术博物馆公共领域作品（CC0）。
- 音乐：美国空军乐团 / 海军陆战队乐团录音，美国联邦政府作品，公有领域。
- 字体：Cinzel、Cormorant Garamond（SIL OFL 1.1，许可文本在 `assets/licenses/`）。
- 环境光贴图 `ibl.ktx`：PICO Spatial SDK 示例 WelcomeSpace（Apache License 2.0）。
