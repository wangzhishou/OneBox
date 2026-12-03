# 图片裁剪公共组件重构与统一引擎设计方案

> **文档目的**：沉淀 OneBox 现有图片裁剪功能的历史背景、痛点分析，以及新一代「单一纯 Compose 声明式裁剪引擎」的架构设计、交互规范、分阶段实施路径与 Review 验收清单，供开发落地与代码评审使用。

---

## 1. 历史背景与现状盘点

OneBox 在演进过程中，图片裁剪逐步分化出了多套独立实现，分别源自上游 ImageToolbox 遗产与 OneBox 自研重构，目前在代码库中存在以下主要入口：

| 入口模块 | 核心文件 | 底层引擎 | 现有能力 | 输出契约 | 主要问题 |
| --- | --- | --- | --- | --- | --- |
| **图片创作**<br>`feature:markup-layers` | `feature/markup-layers/.../tools/crop/CropToolScreen.kt` | 纯自研 Compose 画布（`graphicsLayer` 实时预览 + 自绘 `CropOverlay`） | 4 种比例、0.1° 横向刻度盘、90° 旋转、水平/垂直翻转 | 结构化参数 `BaseTransformSpec`（`rotationSteps` + `freeRotation` + `flipH/V` + 归一化 `NormalizedRect`），由 `MarkupLayersComponent.applyBaseTransform` 作用于全分辨率原图并重映射所有图层与蒙版 | 仅支持矩形基础裁剪；不支持双指缩放查看细节、异形蒙版、自由四角透视矫正 |
| **单图编辑 / 压缩**<br>`feature:single-edit` | `feature/single-edit/.../components/CropEditOption.kt` | 依赖 `feature:crop` 的 `Cropper.kt`，内部按模式切换 3 套第三方引擎：<br>1. `UCropper`（常规矩形+旋转）<br>2. `SmartToolFactory ImageCropper`（异形蒙版）<br>3. `OpenCV FreeCornersCropper`（自由四角） | 全量比例、滑杆旋转、异形蒙版（圆角/切角/几何图形/自定义图片）、自由四角透视矫正 + 放大镜 | 直接回调裁剪后的 `Bitmap`（`onGetBitmap`） | 1. 底部 `FullscreenEditOption` 竖向堆叠 3 张大卡片，挤占 ~60% 屏高，预览区极小；<br>2. 需先点 FAB 裁一次、再点顶栏 √ 应用，两步割裂；<br>3. 选蒙版后强制切到 `NoRotation` 引擎，无法同时旋转；<br>4. 缺少 90° 旋转与翻转 |
| **独立裁剪工具**<br>`feature:crop` | `feature/crop/.../CropContent.kt`（包名仍为 `com.t8rin.imagetoolbox.feature.crop`） | 同上（`Cropper.kt` 三引擎） | 同单图编辑 + 选图、导出格式选择、保存与分享 | 内部更新 `Bitmap` 后保存/分享 | 与单图编辑存在相同交互痛点，且仍停留在上游 `com.t8rin.*` 包名 |
| **拍照后快速编辑**<br>`core:camera` | `core/camera/.../PhotoEditScreen.kt` | 直接调用 `SmartToolFactory ImageCropper` | 基础矩形裁剪 | 输出裁剪 `Bitmap` | 后续可顺带切换为公共组件（非本期强依赖） |
| **证件照**<br>`feature:id-photo` | `feature/id-photo/.../components/IdPhotoCropper.kt` | 直接调用 `SmartToolFactory ImageCropper` | 固定规格比例 + 人像参考线 | 输出裁剪 `Bitmap` | **强绑定证件照人像参考线与业务规格，本期保持独立，不强行合并** |

### 为什么不继续在旧“三引擎方案”上修修补补

1. **体验割裂**：切换蒙版、常规裁剪、自由四角时会卸载/重建不同画布，画面跳变、手势习惯不一致，且蒙版与旋转/翻转无法同时叠加。
2. **历史包袱重**：`uCrop` 本质是十年前的 Android View + JNI（在 APK 中带入 4 个 ABI 的 `libucrop.so`）硬包一层 Compose，难以配合液态玻璃（Glass）、edge-to-edge 安全区与 Compose 动画。
3. **无法统一输出契约**：第三方库黑盒直接吐 `Bitmap`，无法向图片创作提供非破坏性的 `NormalizedRect` / 变换参数，导致维护两套裁剪 UI 成为必然。

---

## 2. 总体技术方案：单一纯 Compose 声明式引擎 + 非破坏性参数模型

参考 iOS 相册、Google Photos、Lightroom 等现代图像编辑器的架构演进方向，**不再拼凑第三方裁剪库，直接新建一套 100% Compose + Android 原生 SDK 的单一统一裁剪引擎**。

### 2.1 三层解耦架构

```text
┌───────────────────────────────────────────────────────────────────────────┐
│  1. 状态与契约层（不可变模型，不依赖 Android 图形 API）                        │
│     CropSpec / NormalizedRect / CropMaskSpec / PerspectiveQuad            │
│     CropCapabilities / CropEditorMode                                     │
├───────────────────────────────────────────────────────────────────────────┤
│  2. 统一画布与横向交互层（100% Jetpack Compose）                             │
│     UnifiedCropEditor                                                     │
│     ├─ CropTopBar（取消 / 标题 / 重置 + 确认，一步到位）                      │
│     ├─ UnifiedCropCanvas（单画布承载缩放平移/旋转翻转/九宫格/蒙版/自由四角）   │
│     └─ CropBottomChrome（通栏 glassDense + 横滑一级 Tab + 单行横滑子面板）    │
├───────────────────────────────────────────────────────────────────────────┤
│  3. 无 UI 渲染服务层（Dispatchers.Default，供 UI 与 AI Agent 复用）           │
│     ImageCropService                                                      │
│     ├─ 常规变换：单次 android.graphics.Matrix 合成（旋转+翻转+裁剪）          │
│     ├─ 异形蒙版：Canvas.saveLayer + SRC_IN（可与旋转叠加）                 │
│     └─ 透视矫正：android.graphics.Matrix.setPolyToPoly（8 自由度单应性变换）  │
└───────────────────────────────────────────────────────────────────────────┘
```

### 2.2 模块与包名落点

- **新代码统一使用 `com.wanbaohe.*` 包名**，禁止在 `com.t8rin.*` 下继续扩展。
- **实际落点**：新建轻量共享模块 `core/crop`（`com.wanbaohe.core.crop`），状态模型、无 UI 渲染服务（`ImageCropService` / `CropBitmapRenderer`）、公共 Compose UI 与手势引擎内聚在同一模块，由 `feature:markup-layers`、`feature:single-edit`、`feature:crop`、`core:camera` 共同依赖。
- **依赖收益**：新引擎 100% 基于 Compose + Android SDK（`Matrix`、`Canvas`、`Path`、`PorterDuff`）；在同步完成 `AspectRatioSelector`、`core:camera`（`PhotoEditScreen`）与 `feature:id-photo`（`IdPhotoCropper`）纯 Compose 迁移后，已彻底移除 `libs.onebox.ucrop`（含 `libucrop.so`）及 `libs.onebox.cropper`，零第三方裁剪库依赖。

### 2.3 核心数据契约设计

```kotlin
package com.wanbaohe.core.crop.model

/** 归一化矩形（坐标 0f..1f，相对于旋转/翻转后的包围盒） */
@Immutable
data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    companion object { val Full = NormalizedRect() }
}

/** 自由四角透视多边形（4 个归一化顶点：TL, TR, BR, BL） */
@Immutable
data class PerspectiveQuad(
    val topLeft: NormalizedPoint = NormalizedPoint(0f, 0f),
    val topRight: NormalizedPoint = NormalizedPoint(1f, 0f),
    val bottomRight: NormalizedPoint = NormalizedPoint(1f, 1f),
    val bottomLeft: NormalizedPoint = NormalizedPoint(0f, 1f),
)

/** 异形蒙版规格（所有能力可与旋转/翻转正交叠加） */
@Immutable
sealed interface CropMaskSpec {
    data object Rect : CropMaskSpec
    data class RoundedRect(val radiusPercent: Int = 20) : CropMaskSpec
    data class CutCorner(val radiusPercent: Int = 20) : CropMaskSpec
    data class PresetShape(val id: String) : CropMaskSpec   // 复用 core/resources 与 MaterialShapes
    data class ImageMask(val uri: String) : CropMaskSpec    // 自定义图片蒙版
}

/** 非破坏性裁剪全量参数（单次会话的唯一事实来源） */
@Immutable
data class CropSpec(
    val rotationSteps: Int = 0,               // 0, 1, 2, 3（90° 步进）
    val freeRotation: Float = 0f,             // -45f..45f（0.1° 步进）
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val aspectRatio: Float? = null,           // null 表示自由比例
    val cropRect: NormalizedRect = NormalizedRect.Full,
    val mask: CropMaskSpec = CropMaskSpec.Rect,
    val perspectiveQuad: PerspectiveQuad? = null, // 非空时启用自由四角透视矫正模式
)

/** 业务能力开关（按调用方按需裁剪底部 Tab） */
@Immutable
data class CropCapabilities(
    val enableAspectRatio: Boolean = true,
    val enableRotateFlip: Boolean = true,
    val enableMask: Boolean = false,
    val enableFreeCorners: Boolean = false,
    val aspectRatioPresets: List<CropAspectPreset> = DefaultCropAspectPresets,
)
```

### 2.4 双模式输出对接

同一个 `UnifiedCropEditor` 组件，通过明确的结果回调同时满足两类业务方：

1. **参数模式（`onConfirmSpec: (CropSpec) -> Unit`）**：
   - 供 `feature:markup-layers`（图片创作）使用；
   - 直接把 `CropSpec` 映射给 `MarkupLayersComponent.applyBaseTransform(...)`，全分辨率原图变换与上方图层/蒙版仿射重映射链路零损耗保留。
2. **位图模式（`onConfirmBitmap: (Bitmap) -> Unit`）**：
   - 供 `feature:single-edit`（单图编辑/压缩）与 `feature:crop`（独立裁剪）使用；
   - 点击确认后内部在 `Dispatchers.Default` 调用 `ImageCropService.apply(sourceBitmap, spec)` 直接返回结果 `Bitmap`。

---

## 3. UI 与交互规范（最大化预览空间 + 横向滚动）

整体交互严格以图片创作（`CropToolScreen`）的简洁流畅手感为基准，并遵循 OneBox `AGENTS.md` 中的 Glass / 极致扁平 / 编辑器底栏规范：

### 3.1 纵向空间分配

```text
┌──────────────────────────────────────────────┐
│  [取消]         裁剪与旋转       重置  [确认]  │  ← EnhancedTopAppBar(Center)，一步确认
├──────────────────────────────────────────────┤
│                                              │
│                                              │
│                 实时预览画布                   │  ← Modifier.weight(1f)
│         （常态占比 ≥ 70%，收起面板 ≥ 80%）      │     透明棋盘格 / 九宫格 / 蒙版 / 自由角
│                                              │
│                                              │
├──────────────────────────────────────────────┤
│  [ 紧凑单行横向滚动子面板（约 72~96dp） ]       │  ← 点击已选 Tab 可平滑折叠/展开
├──────────────────────────────────────────────┤
│  [比例]   [旋转]   [蒙版*]   [自由角*]         │  ← 通栏 glassDense 底栏（约 56dp）
└──────────────────────────────────────────────┘
（* 号为可选能力 Tab：图片创作隐藏，单图编辑与独立裁剪开启）
```

### 3.2 各区域交互细节

1. **顶栏（`EnhancedTopAppBarType.Center`）**：
   - 左侧：`CancelButton`（取消并放弃本次未提交改动）；
   - 中间：居中标题（支持 marquee）；
   - 右侧：`TextButton("重置")`（仅在 `spec != CropSpec()` 时高亮可用）+ `ConfirmButton("确认")`；
   - **彻底移除旧版“先点右下角 FAB 裁剪、再点顶栏 √ 应用”的两步割裂操作**，改为所见即所得、点确认一步生效。
2. **底部一级 Tab 栏（对齐 `GlassEditorBottomChrome`）**：
   - 通栏铺满、顶部圆角（`ThemeCorners(topStart = 24.dp, topEnd = 24.dp)`）、`glassDense` 材质，无多余描边；
   - 宽屏均分、窄屏支持横向滚动；
   - **点未选 Tab 展开对应子面板，再点当前已选 Tab 收起子面板**（并显示折叠态提示图标），让用户需要精细拖裁剪框时可一键把画布扩到最大；
   - 独立裁剪页（`feature:crop`）可在右侧 `trailingAction` 或顶栏挂载导出格式/保存入口，不占用底部额外垂直高度。
3. **各 Tab 的横向滚动子面板（严禁竖向堆叠大卡片）**：
   - **比例（Ratio）**：单行 `LazyRow` 横向滚动，复用图片创作的「小比例矩形示意框 + 文字」轻样式（如 `自由 / 原始 / 1:1 / 3:4 / 4:3 / 9:16 / 16:9 / 5:4 / 21:9 ...`），选中态通过 `primaryContainer` 容器色表达，不加厚重边框。
   - **旋转（Rotate）**：上方紧凑横向刻度盘（`-45° ~ 45°`，0.1° 步进，参考 `CropToolScreen.RotationDial`，高度压缩至 ~48dp）+ 下方单行横滑 4 个快捷按钮（左转 90°、右转 90°、水平翻转、垂直翻转）。
   - **蒙版（Mask）**：单行 `LazyRow` 横向滚动异形图标（复用 `core/resources` 现有自定义 Shape 与 `MaterialShapes` + 末尾自定义图片蒙版）；仅当选中「圆角矩形」或「切角矩形」时，在蒙版行上方平滑展开一条紧凑的圆角半径滑杆。
   - **自由角（Free corners）**：切入 4 点透视多边形编辑模式；子面板仅展示单行横滑紧凑开关芯片（`限制在图内`、`放大镜`），不再使用高大卡片。
4. **视觉与资源红线（必须遵守 `AGENTS.md`）**：
   - 全量支持 Glass 效果与 M3 Container 色系，禁止硬编码色值、禁止容器色 `.copy(alpha = ...)`；
   - 优先使用项目自定义图标（`core/resources/.../icons/`、`LineEditorIcons`、`SolidEditorIcons`），如缺少合适图标主动向需求方确认，勿直接回退 M3 默认图标；
   - 所有用户可见文案必须抽进 `core/r/src/main/res/values*` 全量语言目录，禁止硬编码字符串。

---

## 4. 核心算法与工程避坑要点

实现新引擎时，以下 4 个技术细节直接决定最终手感与稳定性，必须一次性做扎实：

1. **旋转防露白（自动贴边缩放）**：
   - 拖动自由旋转刻度盘（`-45° ~ 45°`）时，根据旋转角 $\theta$ 与裁剪框宽高比，实时计算使旋转后图像完全覆盖裁剪框的最小外接缩放系数，并平滑应用到 `graphicsLayer`，避免旋转时裁剪框四角露出黑边或透明角。
2. **双指缩放与平移约束**：
   - 未放大时单指平移裁剪框，已放大或双指时平移/缩放底图；裁剪框 8 个手柄（4 角 L 形 + 4 边短杠）命中检测优先（热区 ≥ `28dp`），裁剪坐标随 `zoom / pan` 同步更新；
   - 缩放和平移只是会话内的视口状态，确认时通过逆变换收敛为最终 `cropRect`，不额外污染 `CropSpec`，因此图片创作的图层/蒙版仍复用同一仿射重映射；
   - 手势期间按旋转后原图有效区域持续约束缩放和平移，避免松手后才露白回弹；最小缩放变化不得重启正在进行的裁剪手柄手势；
   - 输出视口必须以 `zoom / pan / cropRect` 为 key 用 `LaunchedEffect` 同步，`SideEffect` 不订阅状态，不能依赖它触发输出参数重算；自由角度变化时同步重算锁比例裁剪框，渲染端按目标比例居中取整并预留少量边缘覆盖余量。
3. **统一无 UI 渲染管线（`ImageCropService`）**：
   - **常规 + 蒙版模式**：由 `ImageCropService` 用单次 `Matrix` 完成 `flip → rotate → crop`，`BaseImageTransformer` 只做图片创作参数适配；若 `mask != Rect`，在 `saveLayer` 中先绘制实心形状或图片蒙版，再以 `PorterDuff.Mode.SRC_IN` 绘制源图，单次完成抗锯齿合成且路径外自然透明。自定义图片蒙版预览按当前裁剪框叠加，与最终出图顺序一致。**由此支持“旋转 + 翻转 + 异形蒙版”同时生效**。
   - **自由四角模式**：使用 `android.graphics.Matrix.setPolyToPoly(src4Points, 0, dstRect4Points, 0, 4)` 完成 8 自由度单应性透视变换，输出目标尺寸按四边形对边最大长度推导，零 OpenCV 依赖即可稳定运行。
4. **性能与大图内存安全**：
   - 预览画布始终使用降采样图（最长边 ≤ 2048px）保证 60/120fps 跟手；确认时在 `Dispatchers.Default` 对全分辨率原图执行单次出图，并接入内存预算检查（参考 `ImageMemoryBudget`）防止超高像素图 OOM；
   - 所有 `LazyRow` 必须配置稳定 `key` 与 `contentType`，避免重组抖动；液态玻璃在滑动期间保持连续绘制，禁止按 `isScrollInProgress` 切换材质。

---

## 5. 分阶段实施计划

建议在独立 `git worktree`（`.worktrees/feat-unified-crop`）下按以下 4 个阶段推进，每阶段保持可编译、可验证：

- **Phase 1：搭建核心引擎与公共 UI**
  - 新增 `CropSpec`、`CropCapabilities` 等不可变模型；
  - 实现无 UI 的 `ImageCropService`（覆盖常规矩阵变换、异形蒙版、自由四角 `setPolyToPoly`）；
  - 实现 `UnifiedCropEditor`（顶栏 + 单画布手势与防露白 + 底部通栏 `glassDense` 横滑面板）；
  - 补齐 `core/r/src/main/res/values*` 全量多语言字符串。
- **Phase 2：迁移图片创作（`feature:markup-layers`）**
  - 将 `EditorScaffold.kt` 中的 `CropToolScreen` 切换为 `UnifiedCropEditor`（参数模式，仅开启比例 + 旋转翻转）；
  - 验证全分辨率原图裁剪、图层/蒙版重映射、Undo/Redo 与旋转防露白无回归；
  - 彻底删除旧 `CropToolScreen.kt` 冗余代码。
- **Phase 3：迁移单图编辑（`feature:single-edit`）与独立裁剪（`feature:crop`）**
  - 重写 `CropEditOption.kt`，接入 `UnifiedCropEditor`（位图模式，全量开启比例 + 旋转翻转 + 蒙版 + 自由角）；
  - 改造 `CropContent.kt` 并迁包名至 `com.wanbaohe.crop`，保留选图、导出格式选择、保存/分享与 `ActivityLogRecorder` / DeepLink 支持；
  - 彻底清理旧 `Cropper.kt`、`FreeCornersCropToggle.kt`、`CropRotationSelector.kt`、`CropMaskSelection.kt` 等废弃文件。
- **Phase 4：依赖瘦身与收尾验证**
  - 完成 `AspectRatioSelector`、`core/camera/PhotoEditScreen.kt`、`feature/id-photo/IdPhotoCropper.kt` 去第三方化迁移；
  - 从全仓及版本目录彻底移除 `libs.onebox.ucrop`（释放 `libucrop.so` 包体）与 `libs.onebox.cropper`，并删除废弃的 `libs/cropper` 目录、`dimens.xml` 与 `FreeCornersCropper.kt`；
  - 执行编译验证：`./gradlew :app:assembleGoogleArm64Debug` 与 `./gradlew :app:assembleFossArm64Debug`。

---

## 6. Code Review 验收清单

后续代码提交后，将按以下清单逐项 Review：

- [ ] **单一引擎原则**：全流程仅有一套 Compose 画布引擎，不再存在 `UCropper` / `ImageCropper` / `FreeCornersCropper` 切换；蒙版与旋转/翻转可同时叠加。
- [ ] **架构与包名**：新代码全部位于 `com.wanbaohe.*`；渲染逻辑收敛于无 UI 的 `ImageCropService`（运行在 `Dispatchers.Default`），UI 层不直接处理重度 Bitmap 编解码。
- [ ] **空间与交互**：预览区常态占比 ≥ 70%；操作区全部横向滚动、无竖向大卡片堆叠；点已选 Tab 可收起面板；顶栏一步确认，无两步割裂操作。
- [ ] **手感与边界**：自由旋转有防露白自动缩放；双指缩放/拖动与 8 手柄手势无冲突，手势期间持续约束有效区域；大图不 OOM、无主线程卡顿。
- [ ] **UI 规范与多语言**：严格遵循 Glass + M3 Container 扁平风（无硬编码色值、无 `.copy(alpha=...)`、无多余边框）；使用项目自定义图标；全量语言 `strings.xml` 已补齐。
- [ ] **清理彻底**：废弃文件、无用资源与死代码已彻底删除，无空兼容壳；Google 与 FOSS 渠道均编译通过。
