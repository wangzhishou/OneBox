# OneBox 启动速度与页面滑动流畅度优化总结（Review 修订版）

- **Worktree 路径**：`/Users/wangzhishou/App/onebox-android/.worktrees/perf-startup-scroll`
- **分支名**：`perf/startup-scroll-optimization`（基于 `main` 提交 `779e33941`，主工作区 `main` 未做任何改动）
- **修订说明**：已按 Review 意见全部修正——回退 Coil 全局 `allowHardware(true)` 与 `4096×4096` 上限改为只读缩略图局部启用、收紧 `compose_compiler_config.conf` 仅声明经审计不可变具体类、移除无效的 `TelemetryInitializer` 清单声明、将 `BaselineProfileGenerator` 改为 UIAutomator 选择器 + 断言并明确标明当前仅接入生成管线尚未产出 profile 文件。

---

## 一、改动总览

| 维度 | 优化项 | 涉及文件 | 状态 / 风险 |
| :--- | :--- | :--- | :--- |
| **启动速度** | 移除 `WorkManagerInitializer` 自动初始化器（已验证合并清单移除） | `app/src/main/AndroidManifest.xml` | 已落地 / 低风险 |
| **启动速度** | 消除 `AppApplication.onCreate()` 主线程重复同步初始化 Firebase，增加 `ENABLE_GMS` 守门 | `app/src/main/java/com/shifenmiao/app/AppApplication.kt` | 已落地 / 低风险 |
| **启动速度** | 消除 `AppActivity` 每 500ms 主线程轮询，改为 `RootComponent.globalChatActive` 事件驱动 | `app/src/main/java/com/shifenmiao/app/AppActivity.kt`、`feature/app/.../RootComponent.kt` | 已落地 / 低风险 |
| **启动速度** | `RootComponent` / `AppComponent` 非首屏依赖改为 `dagger.Lazy` 懒注入 | `feature/app/.../RootComponent.kt`、`feature/common/.../AppComponent.kt` | 已落地 / 低风险 |
| **启动速度** | 接入 `benchmark` 模块、`androidx.baselineprofile` 与 `dexLayoutOptimization`，并用 UIAutomator 选择器重构 `BaselineProfileGenerator` | `settings.gradle.kts`、`app/build.gradle.kts`、`benchmark/build.gradle.kts`、`benchmark/.../BaselineProfileGenerator.kt` | **仅接入管线**（需真机生成 `baseline-prof.txt` 后生效） |
| **滑动流畅度** | 移除 `LocalGlassScrolling` / `GlassScrollEffectScope` 滚动降级，液态玻璃在滚动与停止时共用绘制路径以避免切换闪烁；保留非液态玻璃短路与 `glassVeil()` `remember` 缓存 | `core/ui/.../glass/GlassMaterial.kt` | 已落地 / 滚动期持续承担折射成本 |
| **滑动流畅度** | 首页 `FavoriteScreen` 去 `IntrinsicSize.Max`（改单次测量 `TimelineRowLayout`）、补全 `contentType`、收藏区按行懒加载、消除滚动期 `map`/`Calendar`/`SimpleDateFormat` 高频分配 | `feature/app/.../FavoriteScreen.kt` | 已落地 / 低风险 |
| **滑动流畅度** | 文件浏览器 `FileList` 补全 `contentType`；仅在只读缩略图请求（`FileListItem` / `FileGridItem`）局部开启 `allowHardware(true)` 与尺寸限制并缓存日期格式 | `feature/file-browser/.../FileList.kt`、`FileListItem.kt`、`FileGridItem.kt` | 已落地 / 低风险 |
| **滑动流畅度** | 新增根目录 `compose_compiler_config.conf`，严格仅声明确认不可变的具体类 | `compose_compiler_config.conf` | 已落地 / 低风险 |
| **滑动流畅度** | `ImageLoaderModule` 保留全局 `allowHardware(false)` + `Size.ORIGINAL`（保障编辑/OpenCV/取色/自由裁剪链路），仅移除已剔除 `.so` 的无效解码器（`HeifDecoder`、`AnimatedJxlDecoder`、`DjvuDecoder`） | `core/data/.../ImageLoaderModule.kt` | 已落地 / 低风险 |

---

## 二、Review 意见逐项修正记录

1. **Coil 全局硬件位图与 4096 尺寸上限（高）**：
   - 已恢复 `ImageLoaderModule.kt` 全局 `.allowHardware(false)` 与 `.maxBitmapSize(Size.ORIGINAL)`，同时回退 `AndroidImageGetter.kt` / `AndroidImageTransformer.kt` 的冗余修改，确保 `SpotHealFilter`（OpenCV）、`AutoContentBasedColors`、`UiSettingsState` Emoji 取色、`FreeCornersCropper` 等所有像素/原图链路行为 100% 不变。
   - 改为在明确的只读列表缩略图场景（`FileListItem.kt`、`FileGridItem.kt`）单独对 `ImageRequest` 启用 `.allowHardware(true)`、`size(120)`/`size(216)` 并用 `remember(context, item.uri)` 缓存请求（同时修复了 `FileListItem` 每行新建 `SimpleDateFormat` 与 `setOf(...)` 的问题）。
2. **`compose_compiler_config.conf` 稳定性范围过大（中）**：
   - 已删除 `java.util.Date` 以及 `com.shifenmiao.model.**`、`com.shifenmiao.database.**.entity.*` 等所有整包通配符（避免把含 `var` 的 `SelectedCountryData`、`ChatInputState`、`ItemWithCategoriesAndStats` 误标为 Stable）。
   - 仅保留经核对不可变的类型：`java.time.*`、`android.net.Uri`、`com.shifenmiao.model.activity.ActivityLogEntry`、`com.wanbaohe.file.browser.model.FileItem`。
3. **Baseline Profile 产物与覆盖可靠性（中）**：
   - 文档明确标注当前仅完成插件与生成脚本接入，**尚未产出 `baseline-prof.txt` / `startup-prof.txt`**，需在真机/API 33+ 模拟器运行生成任务后才会产生实际启动与首次滑动收益。
   - `BaselineProfileGenerator.kt` 已移除固定屏幕坐标滑动，改为处理首次启动隐私弹窗后，通过 `Until.findObject(By.scrollable(true))` 定位真实可滚动容器并 `assertNotNull`，再调用 `scrollableContainer.fling(Direction.DOWN / UP)`。
4. **ONNX `TelemetryInitializer` 无效移除（低）**：
   - 已从 `app/src/main/AndroidManifest.xml` 中删除 `ai.onnxruntime.TelemetryInitializer` 的 `tools:node="remove"` 声明，消除 Google Release 合并清单的 `no other declaration present` 警告，仅保留已验证生效的 `WorkManagerInitializer` 移除。

---

## 三、复测命令建议

```bash
cd /Users/wangzhishou/App/onebox-android/.worktrees/perf-startup-scroll
git diff --check
./gradlew :app:compileOneboxArm64DebugKotlin :app:compileGoogleArm64DebugKotlin :app:processGoogleArm64ReleaseManifest
```
