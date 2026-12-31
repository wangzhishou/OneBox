#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <swappy/swappyGL.h>

#include <algorithm>
#include <chrono>
#include <condition_variable>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <utility>

#include "GlRenderer.hpp"
#include "OboeAudio.hpp"
#include "onebox/core/Engine.hpp"

namespace onebox::android {
namespace {

constexpr const char* kEngineLogTag = "OneBoxEngine";
constexpr auto kStopJoinTimeout = std::chrono::milliseconds(250);

// 串行化全局 SwappyGL 与同引擎渲染会话生命周期，仅在后台渲染线程持锁，绝不阻塞主线程。
std::mutex& renderSessionMutex() {
    static std::mutex mutex;
    return mutex;
}

class RenderRuntime : public std::enable_shared_from_this<RenderRuntime> {
public:
    static std::shared_ptr<RenderRuntime> start(
        std::shared_ptr<Engine> engine,
        ANativeWindow* window,
        JNIEnv* env,
        jobject activity
    ) {
        auto runtime = std::shared_ptr<RenderRuntime>(
            new RenderRuntime(std::move(engine), window, env, activity)
        );
        runtime->thread_ = std::thread([runtime] { runtime->run(); });
        return runtime;
    }

    ~RenderRuntime() {
        if (thread_.joinable()) {
            if (thread_.get_id() == std::this_thread::get_id()) {
                thread_.detach();
            } else {
                thread_.join();
            }
        }
    }

    void stop() {
        running_.store(false, std::memory_order_release);
        wakeFrameWaiter();

        bool exited = false;
        {
            std::unique_lock lock(exitMutex_);
            exited = exitCv_.wait_for(lock, kStopJoinTimeout, [this] { return exited_; });
        }

        if (thread_.joinable()) {
            if (exited) {
                thread_.join();
            } else {
                // 驱动层（如 GPU 着色器编译或 swap）偶发阻塞时，绝不在主线程无限等待导致 ANR；
                // 线程闭包持有 shared_ptr<RenderRuntime> 与 shared_ptr<Engine>，返回后会自动安全释放。
                __android_log_print(
                    ANDROID_LOG_WARN,
                    kEngineLogTag,
                    "Render thread still busy after 250ms; detaching async cleanup"
                );
                thread_.detach();
            }
        }
    }

    void resize(int width, int height) {
        width_.store(std::max(1, width), std::memory_order_release);
        height_.store(std::max(1, height), std::memory_order_release);
        requestFrame();
    }

    void requestFrame() {
        if (!engine_->context().supportsIdle) return;
        wakeFrameWaiter();
    }

private:
    RenderRuntime(
        std::shared_ptr<Engine> engine,
        ANativeWindow* window,
        JNIEnv* env,
        jobject activity
    ) : engine_(std::move(engine)),
        window_(window),
        width_(ANativeWindow_getWidth(window)),
        height_(ANativeWindow_getHeight(window)) {
        env->GetJavaVM(&jvm_);
        if (activity) activity_ = env->NewGlobalRef(activity);
    }

    void wakeFrameWaiter() {
        {
            std::lock_guard lock(frameMutex_);
            frameRequested_ = true;
        }
        frameReady_.notify_one();
    }

    void releaseWindowAndActivity(bool jniAttached, JNIEnv* env) {
        if (window_) {
            ANativeWindow_release(window_);
            window_ = nullptr;
        }
        if (activity_) {
            if (jniAttached && env) {
                env->DeleteGlobalRef(activity_);
                activity_ = nullptr;
            } else if (jvm_) {
                JNIEnv* tempEnv = nullptr;
                const jint status = jvm_->GetEnv(reinterpret_cast<void**>(&tempEnv), JNI_VERSION_1_6);
                if (status == JNI_OK && tempEnv) {
                    tempEnv->DeleteGlobalRef(activity_);
                    activity_ = nullptr;
                } else if (status == JNI_EDETACHED && jvm_->AttachCurrentThread(&tempEnv, nullptr) == JNI_OK) {
                    tempEnv->DeleteGlobalRef(activity_);
                    activity_ = nullptr;
                    jvm_->DetachCurrentThread();
                }
            }
        }
        if (jniAttached && jvm_) {
            jvm_->DetachCurrentThread();
        }
    }

    void markExited() {
        {
            std::lock_guard lock(exitMutex_);
            exited_ = true;
        }
        exitCv_.notify_all();
    }

    void run() {
        bool jniAttached = false;
        JNIEnv* env = nullptr;
        struct ExitGuard {
            RenderRuntime* self;
            bool* attached;
            JNIEnv** envPtr;
            ~ExitGuard() {
                self->releaseWindowAndActivity(*attached, *envPtr);
                self->markExited();
            }
        } exitGuard{this, &jniAttached, &env};

        std::unique_lock<std::mutex> sessionLock;
        while (running_.load(std::memory_order_acquire)) {
            if (renderSessionMutex().try_lock()) {
                sessionLock = std::unique_lock<std::mutex>(renderSessionMutex(), std::adopt_lock);
                break;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        }
        if (!running_.load(std::memory_order_acquire) || !window_) return;

        EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if (display == EGL_NO_DISPLAY || eglInitialize(display, nullptr, nullptr) != EGL_TRUE) return;
        const EGLint configAttributes[] = {
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL_RED_SIZE, 8,
            EGL_GREEN_SIZE, 8,
            EGL_BLUE_SIZE, 8,
            EGL_ALPHA_SIZE, 8,
            EGL_NONE,
        };
        EGLConfig config = nullptr;
        EGLint configCount = 0;
        if (eglChooseConfig(display, configAttributes, &config, 1, &configCount) != EGL_TRUE || configCount == 0) {
            eglTerminate(display);
            return;
        }
        const EGLint contextAttributes[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
        EGLContext context = eglCreateContext(display, config, EGL_NO_CONTEXT, contextAttributes);
        EGLSurface surface = eglCreateWindowSurface(display, config, window_, nullptr);
        if (context == EGL_NO_CONTEXT || surface == EGL_NO_SURFACE) {
            if (surface != EGL_NO_SURFACE) eglDestroySurface(display, surface);
            if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
            eglTerminate(display);
            return;
        }
        if (eglMakeCurrent(display, surface, surface, context) != EGL_TRUE) {
            eglDestroySurface(display, surface);
            eglDestroyContext(display, context);
            eglTerminate(display);
            return;
        }

        if (jvm_ && jvm_->AttachCurrentThread(&env, nullptr) == JNI_OK) {
            jniAttached = true;
        }
        const bool swappyInitialized = jniAttached && activity_ && SwappyGL_init(env, activity_);
        const bool useSwappy = swappyInitialized
            && SwappyGL_setWindow(window_)
            && SwappyGL_isEnabled();
        const float maxFps = engine_->context().maxFps;
        if (useSwappy && maxFps <= 0.0F) SwappyGL_setSwapIntervalNS(8'333'333);
        GlRenderer renderer;
        if (!renderer.initialize(width_.load(std::memory_order_acquire), height_.load(std::memory_order_acquire))) {
            if (swappyInitialized) SwappyGL_destroy();
            eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            eglDestroySurface(display, surface);
            eglDestroyContext(display, context);
            eglTerminate(display);
            return;
        }
        RenderGraph graph;
        graph.addPass(std::make_unique<ClearPass>());
        graph.addPass(std::make_unique<Dice3DPass>());
        graph.addPass(std::make_unique<MathPlotPass>());
        graph.addPass(std::make_unique<Starfield3DPass>());
        graph.addPass(std::make_unique<Zodiac3DPass>());
        graph.addPass(std::make_unique<Compass3DPass>());
        graph.addPass(std::make_unique<Atmosphere3DPass>());
        graph.addPass(std::make_unique<IChing3DPass>());
        graph.addPass(std::make_unique<Piano3DPass>());
        graph.addPass(std::make_unique<BoardGame3DPass>());
        graph.addPass(std::make_unique<TileStage3DPass>());
        graph.addPass(std::make_unique<Poem3DPass>());
        graph.addPass(std::make_unique<Survive3DPass>());
        graph.addPass(std::make_unique<Pinball3DPass>());
        graph.addPass(std::make_unique<NoiseTerrain3DPass>());
        graph.addPass(std::make_unique<BrowserStage3DPass>());
        graph.addPass(std::make_unique<Blessing3DPass>());
        graph.addPass(std::make_unique<MysteryBox3DPass>());
        graph.addPass(std::make_unique<DecisionWheel3DPass>());
        graph.addPass(std::make_unique<SDFBatchPass>());
        graph.addPass(std::make_unique<ParticlePass>());
        graph.addPass(std::make_unique<PostProcessPass>(true));

        constexpr double fixedStep = 1.0 / 120.0;
        auto previous = std::chrono::steady_clock::now();
        // 首帧立刻执行一次 update，确保 Surface 刚就绪时就能消费全部待处理指令与场景切换
        double accumulator = fixedStep;
        while (running_.load(std::memory_order_acquire)) {
            if (engine_->context().idle) {
                std::unique_lock lock(frameMutex_);
                frameReady_.wait(lock, [this] {
                    return frameRequested_ || !running_.load(std::memory_order_acquire);
                });
                if (!running_.load(std::memory_order_acquire)) break;
                frameRequested_ = false;
                previous = std::chrono::steady_clock::now();
                accumulator = fixedStep;
            }
            const auto now = std::chrono::steady_clock::now();
            const double frameSeconds = std::min(0.035, std::chrono::duration<double>(now - previous).count());
            previous = now;
            accumulator += frameSeconds;
            int steps = 0;
            while (accumulator >= fixedStep && steps < 3) {
                engine_->update(static_cast<float>(fixedStep));
                accumulator -= fixedStep;
                ++steps;
            }
            if (accumulator > fixedStep * 2.0) {
                accumulator = 0.0;
            }
            engine_->prepareRender();
            renderer.resize(width_.load(std::memory_order_acquire), height_.load(std::memory_order_acquire));
            graph.execute(engine_->context().registry(), renderer);
            if (!running_.load(std::memory_order_acquire)) break;
            if (useSwappy) {
                SwappyGL_swap(display, surface);
            } else {
                eglSwapBuffers(display, surface);
            }
            if (maxFps > 0.0F) {
                const auto minFrameDuration = std::chrono::duration<double>(1.0 / maxFps);
                const auto elapsed = std::chrono::steady_clock::now() - now;
                if (elapsed < minFrameDuration) {
                    std::this_thread::sleep_for(minFrameDuration - elapsed);
                }
            }
        }

        renderer.destroy();
        if (swappyInitialized) SwappyGL_destroy();
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        eglDestroySurface(display, surface);
        eglDestroyContext(display, context);
        eglTerminate(display);
    }

    std::shared_ptr<Engine> engine_;
    ANativeWindow* window_;
    JavaVM* jvm_ = nullptr;
    jobject activity_ = nullptr;
    std::atomic<int> width_;
    std::atomic<int> height_;
    std::mutex frameMutex_;
    std::condition_variable frameReady_;
    bool frameRequested_ = true;
    std::mutex exitMutex_;
    std::condition_variable exitCv_;
    bool exited_ = false;
    std::atomic<bool> running_{true};
    std::thread thread_;
};

class NativeHandle {
public:
    explicit NativeHandle(std::unique_ptr<IGame> game)
        : engine_(std::make_shared<Engine>(std::move(game))), audio_(engine_->audioEvents()) {
        engine_->start();
        if (engine_->context().audioEnabled) audio_.start();
    }

    ~NativeHandle() {
        stopSurface();
        std::lock_guard audioLock(audioMutex_);
        audio_.stop();
    }

    void setSurface(JNIEnv* env, ANativeWindow* window, jobject activity) {
        stopSurface();
        {
            std::lock_guard lock(mutex_);
            if (window) runtime_ = RenderRuntime::start(engine_, window, env, activity);
        }
        if (engine_->context().audioEnabled && window && !paused_.load(std::memory_order_acquire)) {
            std::lock_guard audioLock(audioMutex_);
            audio_.start();
        }
    }

    void stopSurface() {
        std::shared_ptr<RenderRuntime> runtime;
        {
            std::lock_guard lock(mutex_);
            runtime = std::move(runtime_);
        }
        if (runtime) runtime->stop();
        std::lock_guard audioLock(audioMutex_);
        audio_.stop();
    }

    void setPaused(bool paused) {
        paused_.store(paused, std::memory_order_release);
        dispatch(Command{
            static_cast<std::uint32_t>(paused ? CommonCommand::Pause : CommonCommand::Resume),
            0,
            {},
        });
        std::lock_guard audioLock(audioMutex_);
        if (paused) {
            audio_.stop();
        } else {
            std::lock_guard lock(mutex_);
            if (engine_->context().audioEnabled && runtime_) audio_.start();
        }
    }

    void resize(int width, int height) {
        std::lock_guard lock(mutex_);
        if (runtime_) runtime_->resize(width, height);
    }

    void dispatch(const Command& command) {
        if (engine_->dispatch(command) && engine_->context().supportsIdle) {
            std::lock_guard lock(mutex_);
            if (runtime_) runtime_->requestFrame();
        }
    }

    void dispatchPayload(std::uint32_t type, std::vector<std::uint8_t> data) {
        engine_->dispatchPayload(type, std::move(data));
        if (engine_->context().supportsIdle) {
            std::lock_guard lock(mutex_);
            if (runtime_) runtime_->requestFrame();
        }
    }

    Engine& engine() { return *engine_; }

private:
    std::shared_ptr<Engine> engine_;
    OboeAudio audio_;
    std::mutex mutex_;
    std::mutex audioMutex_;
    std::atomic<bool> paused_{false};
    std::shared_ptr<RenderRuntime> runtime_;
};

NativeHandle* handle(jlong value) {
    return reinterpret_cast<NativeHandle*>(value);
}

}  // namespace
}  // namespace onebox::android

using onebox::android::handle;

extern "C" JNIEXPORT jlong JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeCreate(JNIEnv* env, jobject, jstring gameId) {
    const char* id = env->GetStringUTFChars(gameId, nullptr);
    auto game = onebox::GameRegistry::create(id ? id : "");
    if (id) env->ReleaseStringUTFChars(gameId, id);
    if (!game) return 0;
    return reinterpret_cast<jlong>(new onebox::android::NativeHandle(std::move(game)));
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeDestroy(JNIEnv*, jobject, jlong value) {
    delete handle(value);
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeSurfaceCreated(
    JNIEnv* env,
    jobject,
    jlong value,
    jobject surface,
    jobject activity
) {
    auto* target = handle(value);
    ANativeWindow* window = surface ? ANativeWindow_fromSurface(env, surface) : nullptr;
    if (target) {
        target->setSurface(env, window, activity);
    } else if (window) {
        ANativeWindow_release(window);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeSurfaceChanged(
    JNIEnv*,
    jobject,
    jlong value,
    jint width,
    jint height
) {
    if (auto* target = handle(value)) target->resize(width, height);
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeSurfaceDestroyed(JNIEnv*, jobject, jlong value) {
    if (auto* target = handle(value)) target->stopSurface();
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeDispatchCommand(
    JNIEnv* env,
    jobject,
    jlong value,
    jint type,
    jbyteArray payload
) {
    auto* target = handle(value);
    if (!target) return;
    onebox::Command command{};
    command.type = static_cast<std::uint32_t>(type);
    if (payload) {
        const jsize length = std::min<jsize>(env->GetArrayLength(payload), command.payload.size());
        command.payloadSize = static_cast<std::uint32_t>(length);
        if (length > 0) {
            env->GetByteArrayRegion(payload, 0, length, reinterpret_cast<jbyte*>(command.payload.data()));
        }
    }
    target->dispatch(command);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeReadSnapshot(
    JNIEnv* env,
    jobject,
    jlong value,
    jobject buffer
) {
    auto* target = handle(value);
    if (!target || !buffer) return JNI_FALSE;
    void* address = env->GetDirectBufferAddress(buffer);
    const jlong capacity = env->GetDirectBufferCapacity(buffer);
    if (!address || capacity < static_cast<jlong>(sizeof(onebox::StateSnapshot))) return JNI_FALSE;
    const onebox::StateSnapshot snapshot = target->engine().context().snapshots().read();
    std::memcpy(address, &snapshot, sizeof(snapshot));
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeDispatchPayload(
    JNIEnv* env,
    jobject,
    jlong value,
    jint type,
    jbyteArray payload
) {
    auto* target = handle(value);
    if (!target) return;
    std::vector<std::uint8_t> bytes;
    if (payload) {
        const jsize length = env->GetArrayLength(payload);
        if (length > 0) {
            bytes.resize(static_cast<std::size_t>(length));
            env->GetByteArrayRegion(payload, 0, length, reinterpret_cast<jbyte*>(bytes.data()));
        }
    }
    target->dispatchPayload(static_cast<std::uint32_t>(type), std::move(bytes));
}

extern "C" JNIEXPORT void JNICALL
Java_com_wanbaohe_engine_android_EngineNative_nativeSetPaused(JNIEnv*, jobject, jlong value, jboolean paused) {
    if (auto* target = handle(value)) target->setPaused(paused == JNI_TRUE);
}
