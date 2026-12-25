#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::browser {
namespace {

enum class BrowserStageCommand : std::uint32_t {
    // float[17]: primary(3), secondary(3), tertiary(3), surface(3), onSurface(3), isDark, isGlass
    SetTheme = 256,
    // float[6]: mode(0=home, 1=tabs3d), privacy(0/1), timeOfDay(0..1), tiltX, tiltY, staticMode(0/1)
    SetStageState = 257,
    // float[3]: normX(0..1), normY(0..1 from bottom), strength
    TriggerRipple = 258,
    // float[1]: pulse strength (0..1)
    TriggerFocusPulse = 259,
    // int32 count + count * float[16]
    SetTabCards = 260,
    // float[7]: x, y, vx, vy, r, g, b + int32 count
    SpawnDismissMotes = 261,
    // int32 w, int32 h, uint8[w*h] R8
    UploadGrainR8 = 262,
    // int32 w, int32 h, uint8[w*h] R8
    UploadCausticR8 = 263,
    // int32 w, int32 h, int32 cols, int32 rows, uint8[w*h*4] RGBA
    UploadThumbAtlas = 264,
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

Rgb lerpRgb(const Rgb& a, const Rgb& b, float t) {
    return {
        a.r + (b.r - a.r) * t,
        a.g + (b.g - a.g) * t,
        a.b + (b.b - a.b) * t,
    };
}

float hash01(std::uint32_t x) {
    x ^= x >> 16U;
    x *= 0x7FEB352DU;
    x ^= x >> 15U;
    x *= 0x846CA68BU;
    x ^= x >> 16U;
    return static_cast<float>(x & 0x00FFFFFFU) / 16777215.0F;
}

struct BrowserStageState {
    bool paused = false;
    bool staticMode = false;
    int staticFrames = 0;

    float time = 0.0F;
    float mode = 0.0F;
    float targetMode = 0.0F;
    float privacy = 0.0F;
    float targetPrivacy = 0.0F;
    float timeOfDay = 0.35F;
    float focusPulse = 0.0F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float targetTiltX = 0.0F;
    float targetTiltY = 0.0F;

    bool themeInitialized = false;
    Rgb primary{0.34F, 0.50F, 0.84F};
    Rgb secondary{0.46F, 0.54F, 0.72F};
    Rgb tertiary{0.76F, 0.48F, 0.56F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb onSurface{0.10F, 0.11F, 0.14F};
    float isDark = 0.0F;
    float isGlass = 1.0F;

    Rgb targetPrimary{0.34F, 0.50F, 0.84F};
    Rgb targetSecondary{0.46F, 0.54F, 0.72F};
    Rgb targetTertiary{0.76F, 0.48F, 0.56F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetOnSurface{0.10F, 0.11F, 0.14F};
    float targetIsDark = 0.0F;
    float targetIsGlass = 1.0F;

    std::size_t nextRipple = 0;
    std::uint32_t rngSeed = 20261225U;
};

class BrowserStageScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.supportsIdle = true;
        context.maxFps = 60.0F;

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<BrowserStage3DScene>(sceneEntity);
        scene.transparentBackground = true;
        registry.add<BrowserStageState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<BrowserStageState>();
            auto& scenes = ctx.registry().pool<BrowserStage3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            const float smooth = std::min(1.0F, dt * 8.5F);
            st.primary = lerpRgb(st.primary, st.targetPrimary, smooth);
            st.secondary = lerpRgb(st.secondary, st.targetSecondary, smooth);
            st.tertiary = lerpRgb(st.tertiary, st.targetTertiary, smooth);
            st.surface = lerpRgb(st.surface, st.targetSurface, smooth);
            st.onSurface = lerpRgb(st.onSurface, st.targetOnSurface, smooth);
            st.isDark += (st.targetIsDark - st.isDark) * smooth;
            st.isGlass += (st.targetIsGlass - st.isGlass) * smooth;
            st.mode += (st.targetMode - st.mode) * std::min(1.0F, dt * 10.0F);
            st.privacy += (st.targetPrivacy - st.privacy) * smooth;
            st.tiltX += (st.targetTiltX - st.tiltX) * std::min(1.0F, dt * 7.0F);
            st.tiltY += (st.targetTiltY - st.tiltY) * std::min(1.0F, dt * 7.0F);

            if (!st.staticMode) {
                st.time += dt;
            }

            if (st.focusPulse > 0.001F) {
                st.focusPulse = std::max(0.0F, st.focusPulse - dt * 2.4F);
            }

            bool anyFx = st.focusPulse > 0.001F;
            for (auto& r : scene.ripples) {
                if (r.age >= 0.0F) {
                    r.age += dt;
                    if (r.age > 1.35F) {
                        r.age = -1.0F;
                    } else {
                        anyFx = true;
                    }
                }
            }

            for (auto it = scene.motes.begin(); it != scene.motes.end();) {
                it->life -= dt;
                if (it->life <= 0.0F) {
                    it = scene.motes.erase(it);
                } else {
                    it->x += it->vx * dt;
                    it->y += it->vy * dt;
                    it->vx *= std::max(0.0F, 1.0F - dt * 2.6F);
                    it->vy *= std::max(0.0F, 1.0F - dt * 2.2F);
                    anyFx = true;
                    ++it;
                }
            }

            const bool highMotion = anyFx
                || st.mode > 0.05F
                || std::fabs(st.mode - st.targetMode) > 0.004F
                || std::fabs(st.tiltX - st.targetTiltX) > 0.01F;
            ctx.maxFps = highMotion ? 60.0F : 30.0F;

            scene.time = st.time;
            scene.mode = st.mode;
            scene.isDarkTheme = st.isDark;
            scene.isGlassTheme = st.isGlass;
            scene.privacyBlend = st.privacy;
            scene.timeOfDay = st.timeOfDay;
            scene.focusPulse = st.focusPulse;
            scene.tiltX = st.tiltX;
            scene.tiltY = st.tiltY;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
            scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};

            const bool settled =
                std::fabs(st.mode - st.targetMode) < 0.004F &&
                std::fabs(st.privacy - st.targetPrivacy) < 0.004F &&
                std::fabs(st.isDark - st.targetIsDark) < 0.004F &&
                !anyFx;
            if (st.staticMode && settled) {
                st.staticFrames++;
                if (st.staticFrames >= 3) {
                    ctx.idle = true;
                }
            } else {
                st.staticFrames = 0;
                ctx.idle = false;
            }
        });
    }

    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<BrowserStageState>();
        if (states.empty()) return;
        auto& st = states.front();

        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            st.staticFrames = 0;
            context.idle = false;
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<BrowserStageState>();
        auto& scenes = context.registry().pool<BrowserStage3DScene>();
        if (states.empty() || scenes.empty() || !data) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        switch (static_cast<BrowserStageCommand>(type)) {
            case BrowserStageCommand::SetTheme: {
                if (size < 17 * sizeof(float)) return;
                float v[17]{};
                std::memcpy(v, data, sizeof(v));
                st.targetPrimary = {v[0], v[1], v[2]};
                st.targetSecondary = {v[3], v[4], v[5]};
                st.targetTertiary = {v[6], v[7], v[8]};
                st.targetSurface = {v[9], v[10], v[11]};
                st.targetOnSurface = {v[12], v[13], v[14]};
                st.targetIsDark = std::clamp(v[15], 0.0F, 1.0F);
                st.targetIsGlass = std::clamp(v[16], 0.0F, 1.0F);
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.onSurface = st.targetOnSurface;
                    st.isDark = st.targetIsDark;
                    st.isGlass = st.targetIsGlass;
                    st.themeInitialized = true;
                }
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::SetStageState: {
                if (size < 6 * sizeof(float)) return;
                float v[6]{};
                std::memcpy(v, data, sizeof(v));
                st.targetMode = std::clamp(v[0], 0.0F, 1.0F);
                st.targetPrivacy = std::clamp(v[1], 0.0F, 1.0F);
                st.timeOfDay = std::clamp(v[2], 0.0F, 1.0F);
                st.targetTiltX = std::clamp(v[3], -1.0F, 1.0F);
                st.targetTiltY = std::clamp(v[4], -1.0F, 1.0F);
                st.staticMode = v[5] > 0.5F;
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::TriggerRipple: {
                if (size < 3 * sizeof(float)) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                auto& r = scene.ripples[st.nextRipple % BrowserStage3DScene::kMaxRipples];
                st.nextRipple = (st.nextRipple + 1) % BrowserStage3DScene::kMaxRipples;
                r.x = std::clamp(v[0], 0.0F, 1.0F);
                r.y = std::clamp(v[1], 0.0F, 1.0F);
                r.age = 0.0F;
                r.strength = std::clamp(v[2], 0.1F, 1.5F);
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::TriggerFocusPulse: {
                if (size < sizeof(float)) return;
                float strength = 1.0F;
                std::memcpy(&strength, data, sizeof(float));
                st.focusPulse = std::clamp(strength, 0.0F, 1.0F);
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::SetTabCards: {
                if (size < sizeof(std::int32_t)) return;
                std::int32_t count = 0;
                std::memcpy(&count, data, sizeof(std::int32_t));
                count = std::clamp(count, 0, static_cast<std::int32_t>(BrowserStage3DScene::kMaxCards));
                const std::size_t expected = sizeof(std::int32_t) + static_cast<std::size_t>(count) * 16 * sizeof(float);
                if (size < expected) return;
                scene.cards.resize(static_cast<std::size_t>(count));
                const std::uint8_t* ptr = data + sizeof(std::int32_t);
                for (std::int32_t i = 0; i < count; ++i) {
                    float f[16]{};
                    std::memcpy(f, ptr, sizeof(f));
                    ptr += sizeof(f);
                    auto& c = scene.cards[static_cast<std::size_t>(i)];
                    c.x = f[0];
                    c.y = f[1];
                    c.z = f[2];
                    c.width = f[3];
                    c.height = f[4];
                    c.rotX = f[5];
                    c.rotY = f[6];
                    c.rotZ = f[7];
                    c.scale = f[8];
                    c.alpha = f[9];
                    c.activeGlow = f[10];
                    c.thumbSlot = f[11];
                    c.accentColor = {f[12], f[13], f[14], f[15]};
                }
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::SpawnDismissMotes: {
                if (size < 7 * sizeof(float) + sizeof(std::int32_t)) return;
                float f[7]{};
                std::int32_t count = 16;
                std::memcpy(f, data, sizeof(f));
                std::memcpy(&count, data + sizeof(f), sizeof(count));
                count = std::clamp(count, 1, 28);
                for (std::int32_t i = 0; i < count; ++i) {
                    if (scene.motes.size() >= BrowserStage3DScene::kMaxMotes) {
                        scene.motes.erase(scene.motes.begin());
                    }
                    ++st.rngSeed;
                    const float rx = hash01(st.rngSeed * 17U + 3U) - 0.5F;
                    const float ry = hash01(st.rngSeed * 31U + 11U) - 0.5F;
                    const float rs = hash01(st.rngSeed * 47U + 19U);
                    BrowserStageMote m{};
                    m.x = f[0] + rx * 0.24F;
                    m.y = f[1] + ry * 0.30F;
                    m.vx = f[2] * (0.65F + rs * 0.7F) + rx * 0.45F;
                    m.vy = f[3] + ry * 0.40F + 0.14F;
                    m.maxLife = 0.42F + rs * 0.34F;
                    m.life = m.maxLife;
                    m.size = 6.0F + rs * 10.0F;
                    m.color = {f[4], f[5], f[6], 0.85F};
                    scene.motes.push_back(m);
                }
                wakeUp(context, st);
                break;
            }

            case BrowserStageCommand::UploadGrainR8: {
                if (size < 8) return;
                std::int32_t w = 0, h = 0;
                std::memcpy(&w, data, 4);
                std::memcpy(&h, data + 4, 4);
                if (w > 0 && h > 0 && w <= 512 && h <= 512 && size >= static_cast<std::size_t>(8 + w * h)) {
                    scene.grainWidth = w;
                    scene.grainHeight = h;
                    scene.grainR8.assign(data + 8, data + 8 + w * h);
                    ++scene.grainRevision;
                    wakeUp(context, st);
                }
                break;
            }

            case BrowserStageCommand::UploadCausticR8: {
                if (size < 8) return;
                std::int32_t w = 0, h = 0;
                std::memcpy(&w, data, 4);
                std::memcpy(&h, data + 4, 4);
                if (w > 0 && h > 0 && w <= 512 && h <= 512 && size >= static_cast<std::size_t>(8 + w * h)) {
                    scene.causticWidth = w;
                    scene.causticHeight = h;
                    scene.causticR8.assign(data + 8, data + 8 + w * h);
                    ++scene.causticRevision;
                    wakeUp(context, st);
                }
                break;
            }

            case BrowserStageCommand::UploadThumbAtlas: {
                if (size < 16) return;
                std::int32_t w = 0, h = 0, cols = 4, rows = 3;
                std::memcpy(&w, data, 4);
                std::memcpy(&h, data + 4, 4);
                std::memcpy(&cols, data + 8, 4);
                std::memcpy(&rows, data + 12, 4);
                const std::size_t bytes = static_cast<std::size_t>(w) * static_cast<std::size_t>(h) * 4U;
                if (w > 0 && h > 0 && w <= 2048 && h <= 2048 && cols > 0 && rows > 0 && size >= 16U + bytes) {
                    scene.thumbAtlasWidth = w;
                    scene.thumbAtlasHeight = h;
                    scene.thumbAtlasCols = cols;
                    scene.thumbAtlasRows = rows;
                    scene.thumbAtlasRgba.assign(data + 16, data + 16 + bytes);
                    ++scene.thumbAtlasRevision;
                    wakeUp(context, st);
                }
                break;
            }

            default:
                break;
        }
    }

private:
    static void wakeUp(EngineContext& ctx, BrowserStageState& st) {
        st.staticFrames = 0;
        if (!st.paused) ctx.idle = false;
    }
};

const bool kBrowserStageRegistered = GameRegistry::registerGame("browser_stage_3d", [] {
    return std::make_unique<BrowserStageScene>();
});

}  // namespace
}  // namespace onebox::browser
