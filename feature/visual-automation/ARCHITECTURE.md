# 视觉自动化模块架构说明

## 设计目标

在 App 内部实现「穿透 AI 浮层 + 视觉与语义混合定位」的屏幕自动化操作，无需无障碍权限、无需 Root、无需系统级悬浮窗。

核心闭环：
1. **读屏（`screenshot_ui`）**：跳过挂在 `decorView` 上的 AI 聊天浮层 / 确认框 / 应用内小机器人与背景模糊，直接截取底层业务页面，并叠加 Set-of-Mark `[1]..[N]` 编号框与元素清单；
2. **操屏（`act_on_ui` / `automate_ui_task`）**：竖屏下自动收起 AI 聊天浮层进入「观战模式」，顶部 Glass 胶囊 HUD 展示当前步骤并提供一键急停，动作执行后做画面 Diff 校验与停滞检测；横屏/平板分栏模式自动裁切左侧业务区并映射偏移坐标。

## 架构分层

```text
┌────────────────────────────────────────────────────────────────────────┐
│  App Shell Bridge (feature:app)                                        │
│  AppContent / AdaptiveNavigationLayout / AppActivity                   │
│  - 标记 AI 壳层 Role（AI_CHAT / AI_CONFIRMATION / AI_AUTOMATION_HUD）  │
│  - 同步路由、横屏业务区 Bounds、生命周期与 WindowFocus                 │
│  - 挂载 UiAutomationStatusHud（顶部 Glass 急停胶囊）                   │
├────────────────────────────────────────────────────────────────────────┤
│  Host Coordination & Service Layer (feature:visual-automation)         │
│  UiAutomationHostCoordinator / CurrentActivityProvider                 │
│  VisualAutomationService — 读屏/操屏编排、会话风控授权、Diff 防停滞   │
│  ScreenshotImageProcessor — WebP 压缩 + AppStorageRegistry 缓存        │
├────────────────────────────────────────────────────────────────────────┤
│  Capture & Hierarchy Layer                                             │
│  ScreenshotCapturer — PixelCopy 硬件优先 + 零闪烁分层 / 隐身回退       │
│  UiHierarchyExtractor — Compose RootForTest + View + WebView DOM       │
│  SetOfMarkAnnotator — [1]..[N] 视觉编号标注                            │
│  ScreenDiffDetector — 16×16 灰度指纹变化校验与停滞检测                 │
├────────────────────────────────────────────────────────────────────────┤
│  Action Layer                                                          │
│  TouchInjector — AI 壳层穿透派发 + 非拦截点击/滑动视觉指示圈           │
│  TextInputInjector — Compose InputConnection / WebView JS / EditText   │
├────────────────────────────────────────────────────────────────────────┤
│  AI Vision Client Layer                                                │
│  VisualAIClient — Dispatchers.IO + AIPromptExecutor 引擎回退 +         │
│                   登录/核验/积分预检与扣减 + HttpErrorBodyParser 兜底  │
└────────────────────────────────────────────────────────────────────────┘
```

## 关键设计决策

### 1. AI 壳层隔离（区分「AI 壳层」与「业务弹窗」）

项目中的 `EnhancedModalBottomSheet` 与 `EnhancedAlertDialog` 均通过 `FullscreenPopup` 挂在 `Activity.window.decorView` 下。通过 `PopupOverlayRoles` 给不同用途的浮层打上 View Tag：
- `AI_CHAT`（`AIChatModalBottomSheet`）
- `AI_CONFIRMATION`（`AIGlobalActionOverlay` / `AIQuestionDialog` / `AIQuestionBottomSheet`）
- `AI_AUTOMATION_HUD`（点击指示圈等辅助 View）
- 未标记（`null`）：业务页面弹出的菜单/底部弹窗/对话框，截图与触摸分发予以保留。

同时，应用内悬浮机器人与顶部 HUD 均挂上 `AUTOMATION_IGNORE_SEMANTICS_TAG`，且截屏/注入触摸瞬间通过 `suppressShellOverlays` 临时隐藏，避免遮挡或误点。

### 2. 双轨截图 + 退场防竞态

- **无 AI 壳层覆盖时**（如收起浮层后的观战态、横屏分栏）：直接走 API 26+ `PixelCopy`，完整还原 `WebView`、`SurfaceView`、视频、Liquid Glass 与硬件位图。
- **AI 浮层打开时**（纯读屏穿透）：先走 Z 序分层软件绘制；若命中硬件位图异常、空白帧或 `SurfaceView`，自动降级为单帧隐身 `PixelCopy`（通过 `AutomationBackdropBlurControl` 临时关闭 `DialogBackdropHost` 模糊并隐藏 AI 浮层，截完立即恢复）。
- **退场防竞态**：`awaitAiOverlaysSettled()` 等待 AI 聊天面板与确认对话框淡出动画彻底从 `decorView` 卸载并同步 VSync 后再注入触摸。

### 3. 视觉 + 语义树/DOM Set-of-Mark 混合定位

- 通过 `RootForTest.semanticsOwner` 读取 Compose 语义树，结合原生 View 与 `WebView` 只读 JS DOM 查询提取可交互元素并分配 `[1]..[N]` 编号；
- `AIAction.Click` / `LongPress` / `InputText` 均支持优先传 `elementId`，运行时直接映射为精确窗口中心坐标；未传 `elementId` 时按最近一次 `CaptureContext` 的 `cropRectInWindow` 与截图宽高映射回窗口像素（兼容平板分栏偏移）。

### 4. 多引擎文字输入

`TextInputInjector` 支持：
- **Jetpack Compose `TextFieldState` / `BasicTextField`**：经 `AndroidComposeView.onCreateInputConnection()` 执行 `commitText` 与 `performEditorAction`/`KEYCODE_ENTER`；
- **`WebView`**：向 `document.activeElement` 通过原生 value setter 写入并触发 `input`/`change` 事件；
- **传统 `EditText`**：直接写入与提交。

### 5. 风险分级确认与人工接管

- `wait` / `swipe` / `done` 免确认；
- 普通点击/输入在当前会话租期内确认一次后自动放行；
- 命中高危关键词（支付、购买、删除、清空、转账、发送等）时，`act_on_ui` 强制二次确认，`automate_ui_task` 自动暂停交还用户；
- 运行期间顶部 Glass HUD 随时可点击急停。

## 能力边界

- 仅作用于 OneBox App 进程内部页面（含内置浏览器 `WebView` 与挂在 `decorView` 上的业务弹窗）。
- 标准 Compose `DropdownMenu`/`Dialog` 独立 Window、系统输入法、系统分享面板及外部第三方 App 不在当前 `decorView` 范围内；跨 App 自动化需另行接入 `AccessibilityService + MediaProjection`。
