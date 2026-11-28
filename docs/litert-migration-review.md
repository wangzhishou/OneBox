# 端侧推理框架统一至 LiteRT 改造 Review 文档

本文档汇总本次将端侧视觉推理（本地抠图 + 本地 OCR）从 **ONNX Runtime** 迁移至 **LiteRT `CompiledModel`** 并彻底移除 ONNX Runtime 的全部改动，便于代码 Review 与上线前核对。

## 1. 改造背景与包体收益

改造前项目同时引入两套端侧推理框架（以 `googleArm64Release` 未压缩 `arm64-v8a` `.so` 计）：

- **ONNX Runtime (`1.32.0`)**：`libonnxruntime.so` **35 MB** + `libonnxruntime4j_jni.so` 119 KB（全渠道打包，仅服务本地 OCR 与抠图）。
- **LiteRT-LM (`0.19.1`)**：`liblitertlm_jni.so` **22 MB**（仅 `google`/`foss` 渠道打包，服务本地聊天与翻译）。

改造后统一至 LiteRT 家族：

| 渠道 | 改造前 AI 原生库（未压缩） | 改造后 AI 原生库（未压缩） | 净减少 |
| :--- | :--- | :--- | :--- |
| **Google Play (`google`)** | 57.1 MB（ORT 35.1 + LiteRT-LM 22） | **22 MB**（LiteRT-LM 22 + Play Services 共享视觉运行时 ~0 MB） | **~35 MB** |
| **FOSS (`foss`)** | 57.1 MB | **~30 MB**（LiteRT-LM 22 + 独立 LiteRT ~8 MB，F-Droid 合规） | **~27 MB** |
| **国内 6 渠道** | 35.1 MB（仅 ORT） | **~8 MB**（独立 LiteRT 含 GPU） | **~27 MB** |

## 2. 渠道隔离架构（`:core:litert`）

Google 官方的 [LiteRT in Google Play services CompiledModel API](https://developers.google.com/edge/litert/android/compiled_model_java) 与独立版 [LiteRT 2.4.0](https://developers.google.com/edge/litert/android) 暴露完全相同的 `com.google.ai.edge.litert.*` API，仅 `Environment` 初始化方式不同。因此新增共享模块 `:core:litert` 做单点渠道隔离，上层业务模块零渠道分支：

- **`google` 渠道**（`src/google`）：依赖 `com.google.android.gms:play-services-litert:17.0.0` + `kotlinx-coroutines-play-services:1.10.2`，通过 `PlayServicesLiteRtEnvironmentProvider` 异步调用 `LiteRt.initialize(context, initOptions)`（优先开启 GPU，失败降级 CPU）。
- **`foss` + 国内 6 渠道**（`src/standalone`）：依赖官方 Maven 构件 `com.google.ai.edge.litert:litert:2.4.0` + `litert-gpu:2.4.0`，通过 `StandaloneLiteRtEnvironmentProvider` 同步调用 `Environment.create()`（不引入任何 GMS 闭源库，满足 F-Droid 合规）。

## 3. 全量文件变更清单

### 新增模块与文件
- `core/litert/build.gradle.kts`：`:core:litert` 模块配置与 8 渠道依赖隔离。
- `core/litert/src/main/java/com/wanbaohe/litert/LiteRtEnvironmentProvider.kt`：统一 `Environment` 提供者接口与 GPU 可用性检查。
- `core/litert/src/google/java/com/wanbaohe/litert/PlayServicesLiteRtEnvironmentProvider.kt` & `di/LiteRtFlavorModule.kt`：Google Play 渠道实现与 Hilt 绑定。
- `core/litert/src/standalone/java/com/wanbaohe/litert/StandaloneLiteRtEnvironmentProvider.kt` & `di/LiteRtFlavorModule.kt`：FOSS 与国内 6 渠道实现与 Hilt 绑定。

### 修改文件
- `settings.gradle.kts`：注册 `include(":core:litert")`。
- `gradle/libs.versions.toml`：新增 `litert`、`litert-gpu`（2.4.0）、`play-services-litert`（17.0.0）、`kotlinx-coroutines-play-services`（1.10.2）；彻底移除 `onnxruntime` 与 `onnxruntime-android`。
- `app/proguard-rules.pro`：将 `-keep class ai.onnxruntime.**` 替换为 `com.google.ai.edge.litert.**` 与 `com.google.android.gms.litert.**` JNI 保护规则。
- `core/model/src/main/java/com/shifenmiao/model/remote/RemoteConfig.kt`：在类末尾追加 `litertOcrModel`（`LiteRtOcrModelConfig`）与 `litertCutoutModel`（`LiteRtCutoutModelConfig`），并同步更新 `mergeWithNetwork`、`equals`、`hashCode`。
- `feature/markup-layers/build.gradle.kts`：依赖由 `onnxruntime-android` 切换为 `projects.core.litert`。
- `feature/markup-layers/.../OnnxSubjectCutoutRunner.kt`：底层改为 LiteRT `CompiledModel` + 单线程 GPU 亲和 Dispatcher + 预分配 `TensorBuffer` 复用 + GPU/CPU 自动回退；保留原有类名与调用签名，UI 层零破坏性改动。
- `feature/markup-layers/.../OnnxCutoutModelStore.kt`：改为动态读取 `RemoteConfig.litertCutoutModel`（支持热切 `version` / `url` / `sha256` / `minBytes`），下载后校验哈希并自动清理旧 `.onnx` 与过期 `.tflite`。
- `feature/on-device-ocr/build.gradle.kts`：依赖由 `onnxruntime-android` 切换为 `projects.core.litert`。
- `feature/on-device-ocr/.../PpOcrSpec.kt`：切换为 [PP-OCRv6-Small-LiteRT](https://huggingface.co/litert-community/PP-OCRv6-Small-LiteRT) 文件清单（`det_640` + `rec_320/640/960` + `characters.json` + 可选 `ori.tflite`）。
- `feature/on-device-ocr/.../OcrModelStore.kt`：改为动态读取 `RemoteConfig.litertOcrModel`（`packId` / `url` / `sha256`），按 `packId` 隔离目录并自动清理旧版本目录（含历史 ONNX 目录）。
- `feature/on-device-ocr/.../PpOcrV6Engine.kt`：改为 LiteRT `CompiledModel` 推理，检测采用 640×640 补零填充，识别按行宽懒加载 320/640/960 静态分桶模型并支持超宽行分段拼接，GPU 显式指定 `Precision.FP32`（失败降级 CPU），全生命周期绑定单线程 Dispatcher。
- `feature/on-device-ocr/.../OnDeviceOcrLayoutService.kt`：内部辅助方法 `recognizeLines` 补充 `suspend`。

### 删除文件
- `feature/on-device-ocr/onnxruntime/`（整目录删除）
- `scripts/build_onnxruntime_ocr.sh`（废弃的 ONNX Runtime 定制构建脚本）

## 4. `RemoteConfig` 线上下发协议（动态更新，不写死）

为保证线上老版本（仍使用 ONNX Runtime）不受影响，原有 `ocrModelPackUrl` 字段保持不动；新版本统一读取末尾新增的两个结构体字段（严格追加在 `RemoteConfig` 末尾，满足 `Parcelable` 序列化顺序约束）：

```json
{
  "litertOcrModel": {
    "packId": "ppocrv6-small-litert-v1",
    "url": "https://<your-cdn-domain>/models/ppocrv6-small-litert-v1.zip",
    "sha256": "<64位小写sha256>"
  },
  "litertCutoutModel": {
    "version": "u2net_fp16_v1",
    "url": "https://<your-cdn-domain>/models/u2net_fp16_v1.tflite",
    "sha256": "<64位小写sha256>",
    "minBytes": 4000000
  }
}
```

**动态更新机制**：
- 后续升级模型或切换 CDN 镜像时，只需在 CMS 修改 `packId` / `version`、`url` 和 `sha256`，无需发版。
- 客户端检测到本地不存在新 `packId` / `version` 对应文件时自动拉取新模型，校验通过后自动清理旧版本文件。
- `sha256` 若未下发或留空则跳过哈希校验；下发后执行强校验，不匹配会删除损坏文件并触发报错/重试。

## 5. Review 重点、已修复问题与行为变化

### 已修复的 Review 问题
1. **Gradle 9.9.2 依赖写法修复**：`libs.versions.toml` 中将 `litert` 重命名为 `litert-runtime`（避免与 `litert-gpu` 产生子组类型冲突），`core/litert/build.gradle.kts` 改为直接传 Provider（`"${flavor}Api"(libs.litert.runtime)` / `"${flavor}Implementation"(libs.litert.gpu)`）。
2. **OCR 热切换模型即时生效**：`PpOcrV6Engine` 记录 `loadedPackId`，每次识别前比对 `modelStore.activePackId()`；`packId` 变更时自动释放旧检测/识别/方向模型及字典并按新目录重建，无需重启 App。
3. **抠图已有文件 SHA-256 校验与旧哈希清理**：`OnnxCutoutModelStore` 新增 `.sha256` 校验标记文件与进程内校验缓存——`isReady()` 校验已落盘标记与远端 `sha256` 一致性，`ensureDownloaded()` 在文件损坏或远端 `sha256` 变更时自动删旧重下；同时移除 `PpOcrSpec.kt` 中已废弃的旧 ONNX 哈希常量。
4. **保留断点续传 `.part` 文件**：`OnnxCutoutModelStore.cleanupLegacyModels()` 明确保留当前目标模型的 `.part` 进度文件与 `.sha256` 标记文件，进程重启后可正常续传。
5. **移除抠图下载文案硬编码体积**：`strings.xml`（中/英）去掉过时的 `~4.7 MB` 字样，避免与 `RemoteConfig` 动态下发的实际模型（如 88 MB U²-Net FP16 或 26 MB MODNet）不符。

### 需确认的行为变化与注意事项
1. **OCR 180° 倒置文本行方向分类**：官方 [PP-OCRv6-Small-LiteRT](https://huggingface.co/litert-community/PP-OCRv6-Small-LiteRT) 仓库未提供 `ori.tflite`。当前代码将 `ori.tflite` 设为可选（`TextLineCropper` 的 90° 竖排旋转仍正常工作）；若产品要求保留 180° 倒置行自动纠偏，需将原轻量方向模型转为 `ori.tflite` 一并打入 zip，否则视为接受该行为变化。
2. **线上务必配置 SHA-256**：新版本 `OcrModelStore` 与 `OnnxCutoutModelStore` 均以 `RemoteConfig` 下发的 `sha256` 为准，正式发布前请在 CMS 填齐两个模型的 `sha256` 以确保强校验。
3. **GPU 线程亲和性与精度**：`OnnxSubjectCutoutRunner` 与 `PpOcrV6Engine` 各自持有单线程 `ExecutorCoroutineDispatcher`；OCR GPU 显式配置 `CompiledModel.GpuOptions(precision = Precision.FP32)` 并保留 CPU 降级。
4. **Google Play 隐私声明**：`play-services-litert` 仅在端侧处理图片数据，但 Play Services 会采集设备型号与 API 性能诊断指标（见 [官方文档](https://developers.google.com/edge/litert/android/play_services)），建议在隐私政策中补充说明。

## 6. 本地编译验证与上线 Checklist

- [ ] 在本机终端执行多渠道编译验证：
  ```bash
  ./gradlew :core:model:compileGoogleArm64DebugKotlin \
            :core:litert:compileGoogleArm64DebugKotlin \
            :core:litert:compileFossArm64DebugKotlin \
            :core:litert:compileOneboxArm64DebugKotlin \
            :feature:markup-layers:compileGoogleArm64DebugKotlin \
            :feature:on-device-ocr:compileGoogleArm64DebugKotlin \
            :feature:on-device-ocr:compileOneboxArm64DebugKotlin
  ```
- [ ] 构建 `googleArm64Release` 与 `oneboxArm64Release`，检查 APK/AAB 中 `libonnxruntime.so` 已消失，且 `foss` 渠道不含 GMS 依赖。
- [ ] 上传 `ppocrv6-small-litert-v1.zip` 与 `u2net_fp16_v1.tflite` 至 CDN，并在后台 `RemoteConfig` 配置 `litertOcrModel` 与 `litertCutoutModel`（含 `sha256`）。
- [ ] 真机实测（至少 1 台 Google Play 机型 + 1 台国内机型）：验证首次下载、断点续传、SHA-256 校验、热切换 `packId` 生效、OCR 准确率与耗时、主体抠图边缘效果。
