#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::poem {
namespace {

constexpr float kTwoPi = 6.28318530718F;

enum class PoemCommand : std::uint32_t {
    // int32 mood (0..5), float playChime (0/1)
    SetMood = 256,
    // float[16]: primary(3), secondary(3), tertiary(3), surface(3), onSurface(3), isDark
    SetTheme = 257,
    // float[7]: tiltX, tiltY, scrollProgress, pagerOffset, heroCenterX, heroCenterY, heroRadius
    SetInteraction = 258,
    // float[3]: reciteActive(0/1), audioEnabled(0/1), staticMode(0/1)
    SetPlayback = 259,
    // float[3]: normX, normY(from bottom), strength
    TriggerRipple = 260,
    // float[3]: normX, normY(from bottom), isFavorited(0/1)
    TriggerSealStamp = 261,
    // int32 width, int32 height, uint8[w*h] R8
    UploadXuanTexture = 262,
    // int32 width, int32 height, uint8[w*h] R8
    UploadInkAtlas = 263,
    // float[5]: normX, normY(from bottom), pitchIndex(0..5), isPing(0/1), isRhyme(0/1)
    PlayGuqinNote = 264,
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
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

struct ParticleSim {
    float x = 0.0F;
    float y = 0.0F;
    float vx = 0.0F;
    float vy = 0.0F;
    float depth = 0.5F;
    float phase = 0.0F;
    float rot = 0.0F;
    float spinRate = 0.0F;
    float baseSize = 0.02F;
    float tintMix = 0.0F;
};

struct RippleSim {
    float x = 0.5F;
    float y = 0.5F;
    float age = -1.0F;
    float strength = 0.0F;
};

struct PoemState {
    bool paused = false;
    bool audioEnabled = true;
    bool staticMode = false;
    bool staticFrameRendered = false;
    bool reciteActive = false;

    float time = 0.0F;
    float recitePulse = 0.0F;

    int mood = 5;
    int prevMood = 5;
    float moodBlend = 1.0F;
    int chimeStep = 0;

    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float scrollProgress = 0.0F;
    float pagerOffset = 0.0F;
    float heroCenterX = 0.50F;
    float heroCenterY = 0.52F;
    float heroRadius = 0.28F;

    float targetTiltX = 0.0F;
    float targetTiltY = 0.0F;
    float targetScroll = 0.0F;
    float targetPagerOffset = 0.0F;
    float targetHeroCenterX = 0.50F;
    float targetHeroCenterY = 0.52F;
    float targetHeroRadius = 0.28F;

    Rgb primary{0.34F, 0.48F, 0.72F};
    Rgb secondary{0.48F, 0.54F, 0.68F};
    Rgb tertiary{0.76F, 0.42F, 0.36F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb onSurface{0.10F, 0.11F, 0.14F};
    float isDark = 0.0F;

    Rgb targetPrimary{0.34F, 0.48F, 0.72F};
    Rgb targetSecondary{0.48F, 0.54F, 0.68F};
    Rgb targetTertiary{0.76F, 0.42F, 0.36F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetOnSurface{0.10F, 0.11F, 0.14F};
    float targetIsDark = 0.0F;
    bool themeInitialized = false;

    std::size_t nextRipple = 0;
    std::array<RippleSim, Poem3DScene::kMaxRipples> ripples{};
    std::array<ParticleSim, Poem3DScene::kMaxParticles> particles{};

    float lastPointerX = 0.5F;
    float lastPointerY = 0.5F;
    float pointerMoveCooldown = 0.0F;
};

// Pentatonic D-major guqin harmonic frequencies (宫 商 角 徵 羽 + 高宫)
constexpr std::array<float, 6> kPentatonicHz{293.66F, 329.63F, 369.99F, 440.00F, 493.88F, 587.33F};

void pushTone(EngineContext& ctx, float freq, float dur, float amp) {
    ctx.audioEvents().push(AudioEvent{freq, dur, amp});
}

void playGuqinHarmonic(EngineContext& ctx, PoemState& st) {
    if (!st.audioEnabled) return;
    const float root = kPentatonicHz[static_cast<std::size_t>(st.chimeStep % kPentatonicHz.size())];
    const float fifth = kPentatonicHz[static_cast<std::size_t>((st.chimeStep + 3) % kPentatonicHz.size())];
    st.chimeStep = (st.chimeStep + 1) % static_cast<int>(kPentatonicHz.size());
    pushTone(ctx, root, 0.42F, 0.045F);
    pushTone(ctx, fifth * 2.0F, 0.28F, 0.018F);
}

void playInkDropTone(EngineContext& ctx, const PoemState& st, float normX) {
    if (!st.audioEnabled) return;
    const std::size_t idx = static_cast<std::size_t>(
        std::clamp(static_cast<int>(normX * static_cast<float>(kPentatonicHz.size())), 0, 5)
    );
    pushTone(ctx, kPentatonicHz[idx] * 1.5F, 0.22F, 0.026F);
}

void playSealStampTone(EngineContext& ctx, const PoemState& st, bool favorited) {
    if (!st.audioEnabled) return;
    if (favorited) {
        // Subtle stone seal thud + warm jade resonance
        pushTone(ctx, 146.83F, 0.14F, 0.065F);
        pushTone(ctx, 587.33F, 0.36F, 0.038F);
        pushTone(ctx, 880.00F, 0.24F, 0.018F);
    } else {
        pushTone(ctx, 293.66F, 0.14F, 0.025F);
    }
}

void playGuqinPluck(EngineContext& ctx, const PoemState& st, int pitchIndex, bool isPing, bool isRhyme) {
    if (!st.audioEnabled) return;
    const std::size_t idx = static_cast<std::size_t>(std::clamp(pitchIndex, 0, static_cast<int>(kPentatonicHz.size()) - 1));
    const float baseFreq = kPentatonicHz[idx];
    if (isPing) {
        pushTone(ctx, baseFreq, 0.56F, 0.052F);
        pushTone(ctx, baseFreq * 2.0F, 0.38F, 0.020F);
    } else {
        pushTone(ctx, baseFreq * 1.5F, 0.22F, 0.046F);
        pushTone(ctx, baseFreq * 3.0F, 0.14F, 0.016F);
    }
    if (isRhyme) {
        pushTone(ctx, baseFreq * 2.0F, 0.66F, 0.024F);
    }
}

void spawnRipple(PoemState& st, float nx, float ny, float strength) {
    auto& rip = st.ripples[st.nextRipple];
    rip.x = std::clamp(nx, 0.02F, 0.98F);
    rip.y = std::clamp(ny, 0.02F, 0.98F);
    rip.age = 0.0F;
    rip.strength = strength;
    st.nextRipple = (st.nextRipple + 1) % Poem3DScene::kMaxRipples;

    // Gentle radial wind impulse on nearby drifting particles
    for (auto& p : st.particles) {
        const float dx = p.x - rip.x;
        const float dy = p.y - rip.y;
        const float d2 = dx * dx + dy * dy;
        if (d2 < 0.065F && d2 > 0.0001F) {
            const float d = std::sqrt(d2);
            const float push = (1.0F - d / 0.255F) * 0.16F * std::abs(strength);
            p.vx += (dx / d) * push;
            p.vy += (dy / d) * push;
        }
    }
    st.staticFrameRendered = false;
}

void initParticles(PoemState& st) {
    for (std::size_t i = 0; i < st.particles.size(); ++i) {
        auto& p = st.particles[i];
        const std::uint32_t seed = static_cast<std::uint32_t>(i * 97U + 13U);
        p.x = hash01(seed);
        p.y = hash01(seed + 1U);
        p.depth = 0.22F + hash01(seed + 2U) * 0.78F;
        p.phase = hash01(seed + 3U) * kTwoPi;
        p.rot = hash01(seed + 4U) * kTwoPi;
        p.spinRate = (hash01(seed + 5U) - 0.5F) * 1.4F;
        p.baseSize = 0.011F + hash01(seed + 6U) * 0.017F;
        p.tintMix = hash01(seed + 7U);
        p.vx = 0.0F;
        p.vy = 0.0F;
    }
}

void syncSceneParticles(const PoemState& st, Poem3DScene& scene) {
    int desiredCount = 22;
    float spriteMode = 0.0F;
    switch (st.mood) {
        case 0: // Snow
            desiredCount = 42;
            spriteMode = 0.0F;
            break;
        case 1: // MoonNight (fireflies / mist motes)
            desiredCount = 26;
            spriteMode = 0.0F;
            break;
        case 2: // SpringBlossom (petals)
            desiredCount = 30;
            spriteMode = 1.0F;
            break;
        case 3: // MistyRain (delicate slanted rain)
            desiredCount = 44;
            spriteMode = 3.0F;
            break;
        case 4: // FrontierPeak (wind dust / distant birds)
            desiredCount = 24;
            spriteMode = 2.0F;
            break;
        case 5: // ZenInk (minimal bamboo leaf & ink dust)
        default:
            desiredCount = 18;
            spriteMode = 2.0F;
            break;
    }

    scene.particleCount = static_cast<std::uint32_t>(desiredCount);
    for (int i = 0; i < desiredCount; ++i) {
        const auto& src = st.particles[static_cast<std::size_t>(i)];
        auto& dst = scene.particles[static_cast<std::size_t>(i)];
        dst.x = src.x;
        dst.y = src.y;
        dst.depth = src.depth;
        dst.rotation = src.rot;
        dst.tintMix = src.tintMix;

        if (st.mood == 3) {
            // Slanted fine rain streaks
            dst.size = 0.022F + src.depth * 0.026F;
            dst.rotation = -0.22F;
            dst.alpha = (0.14F + src.depth * 0.22F);
            dst.spriteIndex = 3.0F;
        } else if (st.mood == 2) {
            // Plum/spring petals
            dst.size = src.baseSize * (0.95F + src.depth * 0.75F);
            dst.alpha = 0.22F + src.depth * 0.30F;
            dst.spriteIndex = 1.0F;
        } else if (st.mood == 0) {
            // Snowflakes & sparse plum petals (1 in 5 is a petal)
            const bool isPetal = (i % 5 == 0);
            dst.size = isPetal ? (src.baseSize * 1.15F) : (src.baseSize * (0.45F + src.depth * 0.60F));
            dst.alpha = 0.26F + src.depth * 0.38F;
            dst.spriteIndex = isPetal ? 1.0F : 0.0F;
        } else if (st.mood == 1) {
            // MoonNight glowing firefly/stardust motes
            const float pulse = 0.55F + 0.45F * std::sin(st.time * 1.9F + src.phase);
            dst.size = src.baseSize * (0.38F + src.depth * 0.45F);
            dst.alpha = (0.18F + src.depth * 0.28F) * pulse;
            dst.spriteIndex = 0.0F;
        } else {
            // ZenInk / Frontier: sparse drifting bamboo leaves & soft ink motes
            const bool isLeaf = (i % 3 == 0);
            dst.size = isLeaf ? (src.baseSize * 1.35F) : (src.baseSize * 0.50F);
            dst.alpha = isLeaf ? (0.16F + src.depth * 0.18F) : (0.10F + src.depth * 0.14F);
            dst.spriteIndex = isLeaf ? spriteMode : 0.0F;
        }
    }
}

class PoemScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = true;
        context.supportsIdle = true;
        context.maxFps = 60.0F;

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<Poem3DScene>(sceneEntity);
        auto& state = registry.add<PoemState>(sceneEntity);
        initParticles(state);
        syncSceneParticles(state, scene);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<PoemState>();
            auto& scenes = ctx.registry().pool<Poem3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            if (!st.staticMode) {
                st.time += dt;
            }
            if (st.pointerMoveCooldown > 0.0F) {
                st.pointerMoveCooldown = std::max(0.0F, st.pointerMoveCooldown - dt);
            }

            const float fastT = std::min(1.0F, dt * 8.0F);
            const float themeT = std::min(1.0F, dt * 5.0F);

            st.moodBlend = std::min(1.0F, st.moodBlend + dt * 1.45F);
            st.tiltX += (st.targetTiltX - st.tiltX) * fastT;
            st.tiltY += (st.targetTiltY - st.tiltY) * fastT;
            st.scrollProgress += (st.targetScroll - st.scrollProgress) * fastT;
            st.pagerOffset += (st.targetPagerOffset - st.pagerOffset) * fastT;
            st.heroCenterX += (st.targetHeroCenterX - st.heroCenterX) * fastT;
            st.heroCenterY += (st.targetHeroCenterY - st.heroCenterY) * fastT;
            st.heroRadius += (st.targetHeroRadius - st.heroRadius) * fastT;

            const float targetRecite = st.reciteActive
                ? (0.52F + 0.48F * std::sin(st.time * 2.4F) * std::cos(st.time * 0.9F))
                : 0.0F;
            st.recitePulse += (targetRecite - st.recitePulse) * std::min(1.0F, dt * 4.5F);

            st.primary = mixRgb(st.primary, st.targetPrimary, themeT);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, themeT);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, themeT);
            st.surface = mixRgb(st.surface, st.targetSurface, themeT);
            st.onSurface = mixRgb(st.onSurface, st.targetOnSurface, themeT);
            st.isDark += (st.targetIsDark - st.isDark) * themeT;

            bool hasActiveRipple = false;
            for (std::size_t i = 0; i < Poem3DScene::kMaxRipples; ++i) {
                auto& rip = st.ripples[i];
                if (rip.age >= 0.0F) {
                    rip.age += dt;
                    if (rip.age > 2.2F) {
                        rip.age = -1.0F;
                    } else {
                        hasActiveRipple = true;
                    }
                }
                scene.ripples[i] = {rip.x, rip.y, rip.age, rip.strength};
            }

            // Update particle physics (skipped in static mode)
            if (!st.staticMode) {
                for (auto& p : st.particles) {
                    const float speedScale = 0.45F + p.depth * 0.75F;
                    float baseVx = 0.0F;
                    float baseVy = 0.0F;
                    switch (st.mood) {
                        case 0: // Snow: gentle curl fall
                            baseVx = (0.016F + 0.022F * std::sin(st.time * 0.7F + p.phase)) * speedScale;
                            baseVy = -0.048F * speedScale;
                            break;
                        case 1: // MoonNight: slow floating upward/sideways fireflies
                            baseVx = 0.014F * std::sin(st.time * 0.55F + p.phase) * speedScale;
                            baseVy = 0.012F * std::cos(st.time * 0.45F + p.phase * 1.3F) * speedScale;
                            break;
                        case 2: // SpringBlossom: swirling petals
                            baseVx = (0.032F + 0.025F * std::sin(st.time * 1.1F + p.phase)) * speedScale;
                            baseVy = (-0.032F + 0.014F * std::cos(st.time * 1.3F + p.phase)) * speedScale;
                            break;
                        case 3: // MistyRain: brisk slanted rain
                            baseVx = -0.095F * speedScale;
                            baseVy = -0.44F * speedScale;
                            break;
                        case 4: // FrontierPeak: horizontal wind drift
                            baseVx = 0.055F * speedScale;
                            baseVy = 0.010F * std::sin(st.time * 0.8F + p.phase) * speedScale;
                            break;
                        case 5: // ZenInk: slow floating bamboo leaf / mist
                        default:
                            baseVx = 0.018F * speedScale;
                            baseVy = -0.014F * speedScale + 0.008F * std::sin(st.time * 0.6F + p.phase);
                            break;
                    }

                    // Decay touch-wind velocity impulse
                    const float drag = std::exp(-dt * 2.8F);
                    p.vx *= drag;
                    p.vy *= drag;

                    p.x += (baseVx + p.vx + st.tiltX * 0.022F * p.depth) * dt;
                    p.y += (baseVy + p.vy) * dt;
                    p.rot += p.spinRate * dt;

                    if (p.x > 1.08F) p.x -= 1.16F;
                    if (p.x < -0.08F) p.x += 1.16F;
                    if (p.y < -0.08F) p.y += 1.16F;
                    if (p.y > 1.08F) p.y -= 1.16F;
                }
            }

            // Adaptive FPS: 30fps gentle ambient drift vs 60fps active interaction/transition
            const bool highMotion = hasActiveRipple
                || st.moodBlend < 0.99F
                || std::abs(st.targetPagerOffset - st.pagerOffset) > 0.002F
                || std::abs(st.targetScroll - st.scrollProgress) > 0.002F
                || st.reciteActive
                || st.mood == 3;
            ctx.maxFps = highMotion ? 60.0F : 30.0F;

            // Populate render scene
            scene.time = st.time;
            scene.isDarkTheme = st.isDark;
            scene.transparentBackground = true;
            scene.mood = st.mood;
            scene.prevMood = st.prevMood;
            scene.moodBlend = st.moodBlend;
            scene.pagerOffset = st.pagerOffset;
            scene.scrollProgress = st.scrollProgress;
            scene.tiltX = st.tiltX;
            scene.tiltY = st.tiltY;
            scene.heroCenterX = st.heroCenterX;
            scene.heroCenterY = st.heroCenterY;
            scene.heroRadius = st.heroRadius;
            scene.recitePulse = st.recitePulse;
            scene.staticMode = st.staticMode ? 1.0F : 0.0F;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
            scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};
            syncSceneParticles(st, scene);

            // In static mode, enter idle sleep once mood/theme settles so GPU usage = 0
            if (st.staticMode && !hasActiveRipple && st.moodBlend >= 0.99F) {
                if (st.staticFrameRendered) {
                    ctx.idle = true;
                } else {
                    st.staticFrameRendered = true;
                }
            }
        });
    }

    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<PoemState>();
        if (states.empty()) return;
        auto& st = states.front();

        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            st.staticFrameRendered = false;
            context.idle = false;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::PointerDown) && command.payloadSize >= 8) {
            float xy[2]{};
            std::memcpy(xy, command.payload.data(), sizeof(xy));
            const float ny = 1.0F - xy[1];
            st.lastPointerX = xy[0];
            st.lastPointerY = ny;
            spawnRipple(st, xy[0], ny, 1.0F);
            playInkDropTone(context, st, xy[0]);
            context.idle = false;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::PointerMove) && command.payloadSize >= 8) {
            float xy[2]{};
            std::memcpy(xy, command.payload.data(), sizeof(xy));
            const float ny = 1.0F - xy[1];
            const float dx = xy[0] - st.lastPointerX;
            const float dy = ny - st.lastPointerY;
            if (st.pointerMoveCooldown <= 0.0F && (dx * dx + dy * dy) > 0.008F) {
                st.lastPointerX = xy[0];
                st.lastPointerY = ny;
                st.pointerMoveCooldown = 0.24F;
                spawnRipple(st, xy[0], ny, 0.58F);
                context.idle = false;
            }
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<PoemState>();
        auto& scenes = context.registry().pool<Poem3DScene>();
        if (states.empty() || scenes.empty() || !data) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        switch (static_cast<PoemCommand>(type)) {
            case PoemCommand::SetMood: {
                if (size < 4) return;
                std::int32_t nextMood = 5;
                float playChime = 0.0F;
                std::memcpy(&nextMood, data, 4);
                if (size >= 8) std::memcpy(&playChime, data + 4, 4);
                nextMood = std::clamp(nextMood, 0, 5);
                if (nextMood != st.mood) {
                    st.prevMood = st.mood;
                    st.mood = nextMood;
                    st.moodBlend = 0.0F;
                }
                if (playChime > 0.5F) {
                    playGuqinHarmonic(context, st);
                }
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::SetTheme: {
                if (size < 64) return;
                float v[16]{};
                std::memcpy(v, data, sizeof(v));
                st.targetPrimary = {v[0], v[1], v[2]};
                st.targetSecondary = {v[3], v[4], v[5]};
                st.targetTertiary = {v[6], v[7], v[8]};
                st.targetSurface = {v[9], v[10], v[11]};
                st.targetOnSurface = {v[12], v[13], v[14]};
                st.targetIsDark = v[15];
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.onSurface = st.targetOnSurface;
                    st.isDark = st.targetIsDark;
                    st.themeInitialized = true;
                }
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::SetInteraction: {
                if (size < 16) return;
                float v[7]{};
                const std::size_t count = std::min<std::size_t>(size / 4, 7);
                std::memcpy(v, data, count * sizeof(float));
                st.targetTiltX = std::clamp(v[0], -1.0F, 1.0F);
                st.targetTiltY = std::clamp(v[1], -1.0F, 1.0F);
                st.targetScroll = std::clamp(v[2], 0.0F, 1.0F);
                st.targetPagerOffset = std::clamp(v[3], -50.0F, 50.0F);
                if (count >= 7) {
                    st.targetHeroCenterX = std::clamp(v[4], 0.05F, 0.95F);
                    st.targetHeroCenterY = std::clamp(v[5], 0.05F, 0.95F);
                    st.targetHeroRadius = std::clamp(v[6], 0.08F, 0.65F);
                }
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::SetPlayback: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                st.reciteActive = v[0] > 0.5F;
                st.audioEnabled = v[1] > 0.5F;
                st.staticMode = v[2] > 0.5F;
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::TriggerRipple: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                spawnRipple(st, v[0], v[1], std::clamp(v[2], 0.25F, 1.4F));
                playInkDropTone(context, st, v[0]);
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::TriggerSealStamp: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                const bool fav = v[2] > 0.5F;
                if (fav) {
                    // Negative strength marks cinnabar seal bloom ripple in fragment shader
                    spawnRipple(st, v[0], v[1], -1.15F);
                }
                playSealStampTone(context, st, fav);
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::UploadXuanTexture: {
                if (size < 8) return;
                std::int32_t dims[2]{};
                std::memcpy(dims, data, 8);
                const std::size_t expected = static_cast<std::size_t>(std::max(0, dims[0])) *
                    static_cast<std::size_t>(std::max(0, dims[1]));
                if (dims[0] <= 0 || dims[1] <= 0 || dims[0] > 1024 || dims[1] > 1024 || size < 8 + expected) return;
                scene.xuanWidth = dims[0];
                scene.xuanHeight = dims[1];
                scene.xuanPaperPixels.assign(data + 8, data + 8 + expected);
                scene.xuanRevision += 1;
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::UploadInkAtlas: {
                if (size < 8) return;
                std::int32_t dims[2]{};
                std::memcpy(dims, data, 8);
                const std::size_t expected = static_cast<std::size_t>(std::max(0, dims[0])) *
                    static_cast<std::size_t>(std::max(0, dims[1]));
                if (dims[0] <= 0 || dims[1] <= 0 || dims[0] > 1024 || dims[1] > 1024 || size < 8 + expected) return;
                scene.inkAtlasWidth = dims[0];
                scene.inkAtlasHeight = dims[1];
                scene.inkAtlasPixels.assign(data + 8, data + 8 + expected);
                scene.inkAtlasRevision += 1;
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            case PoemCommand::PlayGuqinNote: {
                if (size < 20) return;
                float v[5]{};
                std::memcpy(v, data, sizeof(v));
                const int pitchIdx = static_cast<int>(std::round(v[2]));
                const bool isPing = v[3] > 0.5F;
                const bool isRhyme = v[4] > 0.5F;
                const float rippleStrength = isRhyme ? -1.05F : (isPing ? 0.85F : 0.62F);
                spawnRipple(st, v[0], v[1], rippleStrength);
                playGuqinPluck(context, st, pitchIdx, isPing, isRhyme);
                st.staticFrameRendered = false;
                if (!st.paused) context.idle = false;
                break;
            }
            default:
                break;
        }
    }
};

const bool kPoemRegistered = GameRegistry::registerGame("poem_ink_stage", [] {
    return std::make_unique<PoemScene>();
});

}  // namespace
}  // namespace onebox::poem
