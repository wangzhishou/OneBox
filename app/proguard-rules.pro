# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes SourceFile,LineNumberTable

# 对于你的应用程序关键包路径，保持更多信息
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,*Annotation*

# If you keep the line number information, uncomment this to
# hide the original source file name.
-renamesourcefileattribute SourceFile

-keepclassmembers class * implements android.os.Parcelable {
  public static final android.os.Parcelable$Creator CREATOR;
}

-keep class * implements com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
-keepclassmembers class * implements com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter {
    <init>(...);
}
-keep class * implements com.t8rin.imagetoolbox.core.filters.domain.model.Filter
-keepclassmembers class * implements com.t8rin.imagetoolbox.core.filters.domain.model.Filter {
    <init>(...);
}
-keepclassmembers class com.t8rin.imagetoolbox.core.filters.** {
    <init>(...);
}
-keep class com.t8rin.imagetoolbox.core.filters.**
-keep class com.t8rin.imagetoolbox.core.filters.*

# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn org.bouncycastle.jsse.BCSSLParameters
-dontwarn org.bouncycastle.jsse.BCSSLSocket
-dontwarn org.bouncycastle.jsse.provider.BouncyCastleJsseProvider
-dontwarn org.conscrypt.Conscrypt$Version
-dontwarn org.conscrypt.Conscrypt
-dontwarn org.conscrypt.ConscryptHostnameVerifier
-dontwarn org.openjsse.javax.net.ssl.SSLParameters
-dontwarn org.openjsse.javax.net.ssl.SSLSocket
-dontwarn org.openjsse.net.ssl.OpenJSSE
-dontwarn sun.security.x509.X509Key

-keep class org.beyka.tiffbitmapfactory.**{ *; }

-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }

-keepnames class com.shifenmiao.model.*
-keepnames class com.shifenmiao.model.** { *; }

-keepnames class com.shifenmiao.network.model.*
-keepnames class com.shifenmiao.network.model.** { *; }

##---------------Begin: 序列化模型保护(kotlinx.serialization)  ----------
# kotlinx serializer 由编译期生成,但 KotlinxJsonParser 的 serializer(Type) 反射桥接
# (ObjectSaver 参数记忆)与 R8 横向类合并仍需以下 keep 兜底

# Application classes that will be serialized/deserialized
-keep class com.shifenmiao.network.model.** { <fields>; }
# TTS 响应模型仅作为 Retrofit 泛型参数出现,R8 full mode 会把整个类 shrink 掉,必须用强 keep
-keep class com.shifenmiao.model.tts.** { *; }
-keepclassmembers class com.shifenmiao.model.** { <fields>; }
-keepclassmembers class com.shifenmiao.ai.model.** { <fields>; }
-keepclassmembers @kotlinx.serialization.Serializable class ** {
  <fields>;
}
-keepclassmembers class ** implements java.io.Serializable {
  <fields>;
}

# Keep ALL AgentTool DTO classes — argument Params/Args DTOs and
# Result/Payload/Response classes alike, nested in the tool class or top-level in the file.
# NOTE: the rules must not use `$` (nested-only): several DTOs are top-level
# file-private classes (e.g. webp_tool's WebpParamsDto, browse_files' BrowseFilesParams).
-keep class com.shifenmiao.ai.agent.tool.builtin.** { *; }

# Same hazard in feature-module AgentTools (e.g. teleprompter's
# ManageTeleprompterParams, calendar's LunarCalendarArgs).
-keep class com.wanbaohe.**.ai.tool.** { *; }

# Keep top-level data classes decoded by kotlinx at runtime.
# R8's horizontal class merging can merge a public data class (e.g. AgentUserQuestionRequest)
# with unrelated classes into a synthetic abstract class, breaking serializer lookup.
-keep class com.shifenmiao.ai.agent.tool.AgentUserQuestionRequest { *; }
-keep class com.shifenmiao.ai.agent.tool.AgentUserQuestionItem { *; }
-keep class com.shifenmiao.ai.agent.tool.AgentUserQuestionOption { *; }
-keep class com.shifenmiao.ai.agent.tool.AgentUserQuestionPresentation { *; }
-keep class com.shifenmiao.ai.agent.tool.InteractivePendingRequestSnapshot { *; }
-keep class com.shifenmiao.ai.agent.tool.LegacyPendingRequest { *; }
-keep class com.shifenmiao.ai.agent.tool.ToolConfirmationRequest { *; }
-keep class com.shifenmiao.model.ai.tool.ConversationToolPolicy { *; }
-keep class com.shifenmiao.model.ai.tool.ToolCatalogItem { *; }
# Jev(System One) 判断模型 DTO: 防横向类合并与字段混淆
-keep class com.shifenmiao.model.ai.JevRequest { *; }
-keep class com.shifenmiao.model.ai.JevResponse { *; }
-keep class com.shifenmiao.model.ai.JevChoiceAnswer { *; }
-keep class com.shifenmiao.ai.utils.AgentToolCallRecord { *; }
-keep class com.shifenmiao.ai.agent.ToolCallRecord { *; }

##---------------End: 序列化模型保护  ----------

-keep class androidx.lifecycle.LiveData { *; }

# ViewModelProvider 通过无参构造器反射创建持久 Web 会话。
-keep public class com.wanbaohe.core.ui.widget.web.PersistentWebContentViewModel {
    public <init>();
}


# Retrofit does reflection on generic parameters. InnerClasses is required to use Signature and
# EnclosingMethod is required to use InnerClasses.
-keepattributes Signature, InnerClasses, EnclosingMethod

# Retrofit does reflection on method and parameter annotations.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Keep annotation default values (e.g., retrofit2.http.Field.encoded).
-keepattributes AnnotationDefault

# Retain service method parameters when optimizing.
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Ignore annotation used for build tooling.
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Ignore JSR 305 annotations for embedding nullability information.
-dontwarn javax.annotation.**

# Guarded by a NoClassDefFoundError try/catch and only used when on the classpath.
-dontwarn kotlin.Unit

# Top-level functions that can only be used by Kotlin.
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*

# With R8 full mode, it sees no subtypes of Retrofit interfaces since they are created with a Proxy
# and replaces all potential values with null. Explicitly keeping the interfaces prevents this.
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>

# Keep inherited services.
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface * extends <1>

# With R8 full mode generic signatures are stripped for classes that are not
# kept. Suspend functions are wrapped in continuations where the type argument
# is used.
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# R8 full mode strips generic signatures from return types if not kept.
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>

# With R8 full mode generic signatures are stripped for classes that are not kept.
-keep,allowobfuscation,allowshrinking class retrofit2.Response

# Keep all classes and fields annotated with @Serializable
-keep @kotlinx.serialization.Serializable class * { *; }

#wechat opensdk
-keep class com.tencent.mm.opensdk.** {
    *;
}

-keep class com.tencent.wxop.** {
    *;
}

#GroMore 聚合 (内含穿山甲) 激励广告 SDK, 与 aar 内置 consumer proguard 互补
-keep class com.bytedance.** { *; }
-keep class com.pangle.** { *; }
-keep class com.bykv.** { *; }
-keep class bykvm*.** { *; }
-keep class com.bytedance.msdk.adapter.** { public *; }
-keep class com.bytedance.msdk.api.** { public *; }
-keep class com.byakv.** { *; }
-keep class com.byazt.** { *; }
-keep class com.ss.android.** { *; }
-keep class ms.bz.bd.** { *; }
-keep class com.volcengine.mobsecBiz.** { *; }
# GroMore/穿山甲引用但 aar 未携带的可选组件(JProtect/keva/sdkmonitor/注解)
# 与旧 support 库桩,运行时均有判空降级;android.app 隐藏 API 在 minSdk 24 之上可用
-dontwarn android.app.Activity$TranslucentConversionListener
-dontwarn android.arch.lifecycle.**
-dontwarn com.bytedance.JProtect
-dontwarn com.bytedance.component.sdk.annotation.**
-dontwarn com.bytedance.framwork.core.sdkmonitor.**
-dontwarn com.bytedance.keva.**
# GroMore 7.8.1.4 的素材窗口复制插件类,aar 未携带、官方 maven 无独立 artifact;
# 运行时经服务端配置(d_p) + 类存在性检查(catch Throwable)双重门控,缺失时功能自动关闭
-dontwarn com.bytedance.msdk.report.plugin.AdnMaterialWindowCopyUtils
-dontwarn com.bytedance.msdk.report.plugin.AdnMaterialWindowCopyUtils$CopyRequest

-keep class com.tencent.mm.sdk.** {
    *;
}
#event bus
-keepattributes *Annotation*
-keepclassmembers class ** {
    @org.greenrobot.eventbus.Subscribe <methods>;
}
-keep enum org.greenrobot.eventbus.ThreadMode { *; }

-keep class com.zackratos.ultimatebarx.ultimatebarx.** { *; }
-keep public class * extends androidx.fragment.app.Fragment { *; }


# Material icons: reflection removed, R8 tree-shaking enabled.
# Only directly-referenced icons in ImageVectorMap are kept.
# (Previously kept all outlined+filled classes for Class.forName usage)
# app/proguard-rules.pro


#baidu
-keep class com.baidu.speech.**{*;}
-keep class com.baidu.tts.**{*;}
-keep class com.baidu.speechsynthesizer.**{*;}

-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }


-keep class com.tencent.mars.** {
  public protected private *;
}

-keep class com.wanbaohe.explorer.** { *; }
-keep class org.eclipse.tm4e.** { *; }
-keep class org.joni.** { *; }

-dontwarn com.google.re2j.**
# qweather SDK
-keep public class com.qweather.sdk.QWeather {
    public *;
}

-keep public class com.qweather.sdk.basic.**{ *; }
-keepclassmembers class com.qweather.sdk.basic** { *; }

-keep public class com.qweather.sdk.parameter.**{ *; }
-keepclassmembers class com.qweather.sdk.parameter** { *; }

-keep public class com.qweather.sdk.response.**{ *; }
-keepclassmembers class com.qweather.sdk.response** { *; }

-keep interface com.qweather.sdk.Callback{  *; }
-keep interface com.qweather.sdk.TokenGenerator{  *; }
-keep public class com.qweather.sdk.JWTGenerator {
    public *;
}

# Suppress warnings for missing optional classes referenced by libraries.
# javax.el.* is referenced by net.engio.mbassy (MBassador) and is not used on Android.
# org.ietf.jgss.* is referenced by com.hierynomus.smbj and is not used on Android.
-dontwarn javax.el.BeanELResolver
-dontwarn javax.el.ELContext
-dontwarn javax.el.ELResolver
-dontwarn javax.el.ExpressionFactory
-dontwarn javax.el.FunctionMapper
-dontwarn javax.el.ValueExpression
-dontwarn javax.el.VariableMapper
-dontwarn org.ietf.jgss.GSSContext
-dontwarn org.ietf.jgss.GSSCredential
-dontwarn org.ietf.jgss.GSSException
-dontwarn org.ietf.jgss.GSSManager
-dontwarn org.ietf.jgss.GSSName
-dontwarn org.ietf.jgss.Oid

# OpenCV 5.1 与 opencv-tools: JNI 层按类名/方法签名回调 Java 封装类(Mat、ORB、
# BFMatcher、Geometry、Imgproc、Utils 等)及枚举常量，R8 full mode 混淆/裁剪后
# release 下图像对齐、长图去重、堆栈合成、像素差异对比会直接 UnsatisfiedLinkError / abort。
-dontwarn org.opencv.geometry.Geometry
-keep class org.opencv.** { *; }
-keep class com.t8rin.opencv_tools.** { *; }

# LiteRT-LM 的 JNI 层按类名和方法名回查 SamplerConfig 等对象;AAR 未携带
# consumer rules,R8 混淆后 nativeCreateConversation 会因找不到方法而直接 abort。
-keep class com.google.ai.edge.litertlm.** { *; }

# LiteRT CompiledModel JNI 反射保护
-keep class com.google.ai.edge.litert.** { *; }

# coil-resvg (SVG 解码): UniFFI 生成的 JNA direct mapping,native 方法名必须与
# libresvg_core.so 导出符号一致;同时 libjnidispatch.so 会按名反射一批 JNA 内部
# 类/方法/字段(Pointer.peer、Native.dispose、Native$ffi_callback.invoke、
# Structure 子类公有字段与无参构造等),被 R8 裁剪/混淆后 release 下 SVG 解码
# 必挂(贴纸/emoji 面板一直 loading)。coil-resvg 与 jna 的 AAR 均未自带
# consumer proguard 规则,故整体保留。
# JNA 内桌面端 AWT 分支(Native$AWT 等)引用 java.awt.*,Android 上永远不会
# 被调用,用 dontwarn 压制缺失类报错。
-dontwarn java.awt.**
-keep class com.hashsequence.coilresvg.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { *; }

# lunar-java (feature/calendar): LunarJavaBridge 全部通过反射调用(Class.forName +
# Method.invoke),无 keep 规则时 R8 会把 com.nlf.calendar 整个裁掉,release 下静默
# 回退到本地简化算法,农历/干支/宜忌全部出错(如 2026-08-14 显示成庚子年腊月十五)。
-keep class com.nlf.calendar.** { *; }

# flavor 专属入口通过 Class.forName("全限定名") 调用（main 源集不能硬引用 google-only 类）。
# R8 的反射追踪覆盖不到 runCatching 里的动态查找，必须显式保名，否则 release 下
# Firebase 初始化 / FCM 补报 / 通知权限提示会静默失效。
-keep class com.shifenmiao.app.channel.GoogleChannelInitializer { *; }
-keep class com.shifenmiao.app.push.FcmTokenUploader { *; }
-keep class com.shifenmiao.app.push.NotificationPermissionPrompter { *; }

# 备注：实测 -repackageclasses 对压缩后的 dex 体积无收益（25.17 vs 25.14 MB），
# 为降低 release 反射路径风险不启用；反射入口已在上方单独 keep。

# 3D 引擎透明 TextureView (GameSurface translucent=true)：R8 优化/混淆该类后，
# release 包在部分 16KB 页面/GFXStream 环境下 SurfaceTexture 会被 HWUI 合成成全透明，
# 引擎正常出帧但画面空白；保留该类及其成员可稳定恢复透明合成。
-keep class com.wanbaohe.engine.android.surface.GameTextureView { *; }
