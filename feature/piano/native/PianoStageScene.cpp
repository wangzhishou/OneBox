#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::piano {
namespace {

enum class PianoCommand : std::uint32_t {
    // float[16]: primary(rgb), secondary(rgb), tertiary(rgb), surface(rgb), onSurface(rgb), isDark
    SetTheme = 256,
    // int32[1]: timbre (0..3), float[4]: sustain(0..1), reverb(0..1), stageBottom(0..1), visibleSemitones(13|25)
    SetConfig = 257,
    // float[1]: peak, float[25]: slotEnergy, float[32]: waveform (232 bytes)
    SetAudioFrame = 258,
    // int32[1]: slotIndex (0..24), float[1]: velocity (0..1)
    TriggerStrike = 259,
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

struct PianoStageState {
    bool paused = false;
    float time = 0.0F;
    float idleTimer = 2.0F;

    int timbre = 0;
    int prevTimbre = 0;
    float morphProgress = 1.0F;

    float sustain = 0.0F;
    float targetSustain = 0.0F;
    float reverb = 0.28F;
    float targetReverb = 0.28F;
    float stageBottom = 0.56F;
    float targetStageBottom = 0.56F;
    float visibleSemitones = 13.0F;
    float targetVisibleSemitones = 13.0F;
    float peak = 0.0F;
    float targetPeak = 0.0F;

    Rgb primary{0.38F, 0.54F, 0.88F};
    Rgb secondary{0.52F, 0.50F, 0.78F};
    Rgb tertiary{0.76F, 0.48F, 0.42F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb onSurface{0.10F, 0.11F, 0.14F};
    float isDark = 0.0F;

    Rgb targetPrimary{0.38F, 0.54F, 0.88F};
    Rgb targetSecondary{0.52F, 0.50F, 0.78F};
    Rgb targetTertiary{0.76F, 0.48F, 0.42F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetOnSurface{0.10F, 0.11F, 0.14F};
    float targetIsDark = 0.0F;
    bool themeInitialized = false;

    std::array<float, Piano3DScene::kVisibleSlots> targetEnergy{};
    std::array<float, Piano3DScene::kVisibleSlots> slotEnergy{};
    std::array<float, Piano3DScene::kVisibleSlots> slotStrike{};
    std::array<float, Piano3DScene::kWaveSamples> targetWave{};
    std::array<float, Piano3DScene::kWaveSamples> waveform{};
};

class PianoStageScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        // PianoAudioEngine manages low-latency polyphonic audio directly; disable Oboe stream here.
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.maxFps = 60.0F;
        auto& registry = context.registry();

        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        registry.add<Piano3DScene>(sceneEntity);
        registry.add<PianoStageState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<PianoStageState>();
            auto& scenes = ctx.registry().pool<Piano3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            st.time += dt;
            const float smoothFast = std::min(1.0F, dt * 11.0F);
            const float smoothMed = std::min(1.0F, dt * 6.5F);

            if (st.morphProgress < 1.0F) {
                st.morphProgress = std::min(1.0F, st.morphProgress + dt * 2.25F);
            }

            st.sustain += (st.targetSustain - st.sustain) * smoothMed;
            st.reverb += (st.targetReverb - st.reverb) * smoothMed;
            st.stageBottom += (st.targetStageBottom - st.stageBottom) * smoothFast;
            st.visibleSemitones += (st.targetVisibleSemitones - st.visibleSemitones) * smoothFast;
            st.peak += (st.targetPeak - st.peak) * smoothFast;
            st.targetPeak *= std::pow(0.20F, dt);

            st.primary = mixRgb(st.primary, st.targetPrimary, smoothMed);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, smoothMed);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, smoothMed);
            st.surface = mixRgb(st.surface, st.targetSurface, smoothMed);
            st.onSurface = mixRgb(st.onSurface, st.targetOnSurface, smoothMed);
            st.isDark += (st.targetIsDark - st.isDark) * smoothMed;

            const float decayRate = st.sustain > 0.5F ? 0.52F : 0.16F;
            const float decayMul = std::pow(decayRate, dt);
            const float strikeMul = std::pow(0.015F, dt);
            float maxEnergy = 0.0F;

            for (std::size_t i = 0; i < Piano3DScene::kVisibleSlots; ++i) {
                st.targetEnergy[i] *= decayMul;
                if (st.targetEnergy[i] < 0.001F) st.targetEnergy[i] = 0.0F;
                const float tgt = st.targetEnergy[i];
                if (tgt > st.slotEnergy[i]) {
                    st.slotEnergy[i] += (tgt - st.slotEnergy[i]) * std::min(1.0F, dt * 26.0F);
                } else {
                    st.slotEnergy[i] += (tgt - st.slotEnergy[i]) * std::min(1.0F, dt * 7.5F);
                }
                if (st.slotEnergy[i] < 0.001F) st.slotEnergy[i] = 0.0F;
                st.slotStrike[i] *= strikeMul;
                if (st.slotStrike[i] < 0.001F) st.slotStrike[i] = 0.0F;
                maxEnergy = std::max(maxEnergy, std::max(st.slotEnergy[i], st.slotStrike[i]));
            }

            const float waveDecay = std::pow(0.08F, dt);
            for (std::size_t i = 0; i < Piano3DScene::kWaveSamples; ++i) {
                st.targetWave[i] *= waveDecay;
                st.waveform[i] += (st.targetWave[i] - st.waveform[i]) * std::min(1.0F, dt * 18.0F);
                if (std::abs(st.waveform[i]) < 0.0008F) st.waveform[i] = 0.0F;
            }

            const bool themeSettled =
                std::abs(st.primary.r - st.targetPrimary.r) < 0.003F &&
                std::abs(st.primary.g - st.targetPrimary.g) < 0.003F &&
                std::abs(st.surface.r - st.targetSurface.r) < 0.003F &&
                std::abs(st.isDark - st.targetIsDark) < 0.003F &&
                std::abs(st.stageBottom - st.targetStageBottom) < 0.002F &&
                std::abs(st.visibleSemitones - st.targetVisibleSemitones) < 0.02F &&
                std::abs(st.sustain - st.targetSustain) < 0.005F &&
                std::abs(st.reverb - st.targetReverb) < 0.005F;

            const bool activelyVibrating =
                maxEnergy > 0.0025F ||
                st.peak > 0.004F ||
                st.morphProgress < 0.999F ||
                !themeSettled;

            if (activelyVibrating) {
                st.idleTimer = 1.65F;
                ctx.idle = false;
            } else {
                st.idleTimer -= dt;
                if (st.idleTimer <= 0.0F) {
                    st.idleTimer = 0.0F;
                    ctx.idle = true;
                }
            }

            scene.time = st.time;
            scene.isDarkTheme = st.isDark;
            scene.transparentBackground = true;
            scene.timbre = st.timbre;
            scene.prevTimbre = st.prevTimbre;
            scene.morphProgress = st.morphProgress;
            scene.sustain = st.sustain;
            scene.reverb = st.reverb;
            scene.peak = st.peak;
            scene.stageBottom = st.stageBottom;
            scene.visibleSemitones = st.visibleSemitones;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
            scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};
            scene.slotEnergy = st.slotEnergy;
            scene.slotStrike = st.slotStrike;
            scene.waveform = st.waveform;
        });
    }

    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<PianoStageState>();
        if (states.empty()) return;
        auto& st = states.front();
        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            st.idleTimer = 1.65F;
            context.idle = false;
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<PianoStageState>();
        if (states.empty() || !data) return;
        auto& st = states.front();

        switch (static_cast<PianoCommand>(type)) {
            case PianoCommand::SetTheme: {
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
                st.idleTimer = 1.65F;
                context.idle = false;
                break;
            }
            case PianoCommand::SetConfig: {
                if (size < 20) return;
                std::int32_t nextTimbre = 0;
                float vals[4]{};
                std::memcpy(&nextTimbre, data, sizeof(nextTimbre));
                std::memcpy(vals, data + 4, sizeof(vals));
                const int clampedTimbre = std::clamp(nextTimbre, 0, 3);
                if (clampedTimbre != st.timbre) {
                    st.prevTimbre = st.timbre;
                    st.timbre = clampedTimbre;
                    st.morphProgress = 0.0F;
                }
                st.targetSustain = std::clamp(vals[0], 0.0F, 1.0F);
                st.targetReverb = std::clamp(vals[1], 0.0F, 1.0F);
                st.targetStageBottom = std::clamp(vals[2], 0.12F, 0.85F);
                st.targetVisibleSemitones = std::clamp(vals[3], 12.0F, 25.0F);
                st.idleTimer = 1.65F;
                context.idle = false;
                break;
            }
            case PianoCommand::SetAudioFrame: {
                constexpr std::size_t kExpected = 4 + (Piano3DScene::kVisibleSlots + Piano3DScene::kWaveSamples) * 4;
                if (size < kExpected) return;
                float peak = 0.0F;
                std::memcpy(&peak, data, sizeof(float));
                st.targetPeak = std::max(st.targetPeak, std::clamp(peak, 0.0F, 1.0F));
                const float* energyPtr = reinterpret_cast<const float*>(data + 4);
                for (std::size_t i = 0; i < Piano3DScene::kVisibleSlots; ++i) {
                    const float e = std::clamp(energyPtr[i], 0.0F, 1.0F);
                    if (e > st.targetEnergy[i]) st.targetEnergy[i] = e;
                }
                const float* wavePtr = energyPtr + Piano3DScene::kVisibleSlots;
                for (std::size_t i = 0; i < Piano3DScene::kWaveSamples; ++i) {
                    st.targetWave[i] = std::clamp(wavePtr[i], -1.0F, 1.0F);
                }
                st.idleTimer = 1.65F;
                context.idle = false;
                break;
            }
            case PianoCommand::TriggerStrike: {
                if (size < 8) return;
                std::int32_t slot = 0;
                float vel = 0.8F;
                std::memcpy(&slot, data, sizeof(slot));
                std::memcpy(&vel, data + 4, sizeof(vel));
                if (slot >= 0 && slot < static_cast<std::int32_t>(Piano3DScene::kVisibleSlots)) {
                    const float clamped = std::clamp(vel, 0.15F, 1.0F);
                    st.slotStrike[slot] = std::max(st.slotStrike[slot], clamped);
                    st.targetEnergy[slot] = std::max(st.targetEnergy[slot], clamped);
                    st.targetPeak = std::max(st.targetPeak, clamped * 0.85F);
                }
                st.idleTimer = 1.85F;
                context.idle = false;
                break;
            }
            default:
                break;
        }
    }
};

const bool kPianoStageRegistered = GameRegistry::registerGame("piano_stage", [] {
    return std::make_unique<PianoStageScene>();
});

}  // namespace
}  // namespace onebox::piano
