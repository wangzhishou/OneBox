#include "SurviveSystems.hpp"

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::survive30s {
namespace {

constexpr std::size_t kMaxParticles = 140U;

struct ObstacleVisual {
    std::array<float, 4> color{};
    std::array<float, 4> accentColor{};
};

std::array<float, 4> mixColor(
    const std::array<float, 4>& a,
    const std::array<float, 4>& b,
    float ratio
) {
    const float t = std::clamp(ratio, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t,
        a[3] + (b[3] - a[3]) * t,
    };
}

ObstacleVisual obstacleVisual(
    const SurvivePalette& palette,
    std::uint32_t colorIndex,
    DifficultyPhase difficulty
) {
    switch (colorIndex % 6U) {
        case 0U:
            return {palette.primaryContainer, palette.onPrimaryContainer};
        case 1U:
            return {palette.tertiaryContainer, palette.onTertiaryContainer};
        case 2U:
            return {palette.secondaryContainer, palette.onSecondaryContainer};
        case 3U:
            return {palette.neutralContainer, palette.onNeutralContainer};
        case 4U:
            return {
                mixColor(palette.primaryContainer, palette.tertiaryContainer, 0.46F),
                palette.onTertiaryContainer,
            };
        default:
            if (difficulty == DifficultyPhase::Warmup) {
                return {
                    mixColor(palette.errorContainer, palette.tertiaryContainer, 0.48F),
                    palette.onTertiaryContainer,
                };
            }
            return {palette.errorContainer, palette.onErrorContainer};
    }
}

float difficultyFactor(const SurviveState& state) {
    return std::clamp(state.elapsedSeconds / kGameDuration, 0.0F, 1.0F);
}

bool isVertical(ObstacleType type) {
    return type == ObstacleType::TopFall || type == ObstacleType::BottomRise;
}

float pointToSegmentDistanceSquared(Vec2 point, Vec2 start, Vec2 end) {
    const Vec2 segment = end - start;
    const float lengthSquared = dot(segment, segment);
    if (lengthSquared <= 0.000001F) return dot(point - start, point - start);
    const float progress = std::clamp(dot(point - start, segment) / lengthSquared, 0.0F, 1.0F);
    const Vec2 closest = start + segment * progress;
    return dot(point - closest, point - closest);
}

void queueObstacle(
    SurviveState& gameState,
    ObstacleType type,
    float radius,
    float verticalSpeed,
    float horizontalSpeed,
    float maxDrift
) {
    const float hw = gameState.worldHalfW;
    const float hh = gameState.worldHalfH;
    const float topZ = playMinZ(gameState) - kPlayerRadius;
    const float x = random(gameState, -hw + radius, hw - radius);
    const float y = random(gameState, topZ + radius, hh - radius);

    PendingObstacle pending{};
    pending.type = type;
    pending.radius = radius;
    pending.colorIndex = static_cast<std::uint32_t>(random(gameState, 0.0F, 6.0F)) % 6U;
    pending.style = static_cast<float>(gameState.difficulty);
    pending.duration = gameState.difficulty == DifficultyPhase::Warmup ? 0.20F : 0.30F;
    pending.remaining = pending.duration;

    switch (type) {
        case ObstacleType::TopFall:
            pending.entryPos = {x, -hh};
            pending.inwardNormal = {0.0F, 1.0F};
            pending.velocity = {random(gameState, -maxDrift, maxDrift), verticalSpeed};
            break;
        case ObstacleType::BottomRise:
            pending.entryPos = {x, hh};
            pending.inwardNormal = {0.0F, -1.0F};
            pending.velocity = {random(gameState, -maxDrift, maxDrift), -verticalSpeed};
            break;
        case ObstacleType::LeftFly:
            pending.entryPos = {-hw, y};
            pending.inwardNormal = {1.0F, 0.0F};
            pending.velocity = {horizontalSpeed, random(gameState, -maxDrift * 0.6F, maxDrift * 0.6F)};
            break;
        case ObstacleType::RightFly:
            pending.entryPos = {hw, y};
            pending.inwardNormal = {-1.0F, 0.0F};
            pending.velocity = {-horizontalSpeed, random(gameState, -maxDrift * 0.6F, maxDrift * 0.6F)};
            break;
    }
    gameState.pending.push_back(pending);
}

void spawnObstacleWave(SurviveState& gameState) {
    const float difficulty = difficultyFactor(gameState);
    const int count = difficulty > 0.5F ? 1 + static_cast<int>(random(gameState, 0.0F, 2.0F)) : 1;
    const float spanH = gameState.worldHalfH * 2.0F;
    const float spanW = gameState.worldHalfW * 2.0F;
    const float verticalSpeed = spanH * random(
        gameState,
        0.34F,
        0.34F + difficulty * 0.52F
    );
    const float horizontalSpeed = spanW * random(
        gameState,
        0.32F,
        0.32F + difficulty * 0.50F
    );
    const float maxDrift = spanW * (0.16F * (0.45F + difficulty));

    for (int index = 0; index < count; ++index) {
        const float radius = 2.0F * random(gameState, 0.022F, 0.056F);
        ObstacleType type = ObstacleType::TopFall;
        if (gameState.difficulty == DifficultyPhase::Rush) {
            switch (static_cast<int>(random(gameState, 0.0F, 3.0F))) {
                case 0: type = ObstacleType::LeftFly; break;
                case 1: type = ObstacleType::RightFly; break;
                default: type = ObstacleType::TopFall; break;
            }
        } else if (gameState.difficulty == DifficultyPhase::Storm) {
            switch (static_cast<int>(random(gameState, 0.0F, 4.0F))) {
                case 0: type = ObstacleType::LeftFly; break;
                case 1: type = ObstacleType::RightFly; break;
                case 2: type = ObstacleType::BottomRise; break;
                default: type = ObstacleType::TopFall; break;
            }
        }
        queueObstacle(gameState, type, radius, verticalSpeed, horizontalSpeed, maxDrift);
    }
}

void updateParticles(SurviveState& gameState, float dt) {
    std::size_t write = 0;
    const float drag = std::max(0.0F, 1.0F - 3.6F * dt);
    for (std::size_t i = 0; i < gameState.particles.size(); ++i) {
        auto& pt = gameState.particles[i];
        pt.age += dt;
        if (pt.age >= pt.lifetime) continue;
        if (pt.homeToPlayer) {
            const Vec2 toPlayer = gameState.playerPos - pt.position;
            const float dist = std::hypot(toPlayer.x, toPlayer.y);
            if (dist < kPlayerRadius * 0.65F && pt.age > 0.12F) continue;
            pt.velocity += toPlayer * (18.0F * dt);
            pt.velocity = pt.velocity * std::max(0.0F, 1.0F - 2.4F * dt);
        } else if (pt.kind > 1.5F) {
            pt.velocity.y -= 0.45F * dt;
            pt.velocity = pt.velocity * std::max(0.0F, 1.0F - 1.2F * dt);
        } else {
            pt.velocity = pt.velocity * drag;
        }
        pt.position += pt.velocity * dt;
        gameState.particles[write++] = pt;
    }
    gameState.particles.resize(write);
}

void updateTrail(SurviveState& gameState, float dt) {
    gameState.trailSampleAccum += dt;
    const float speed = std::hypot(gameState.playerVel.x, gameState.playerVel.y);
    if (gameState.trailSampleAccum >= 0.014F) {
        gameState.trailSampleAccum = 0.0F;
        if (gameState.trailCount < Survive3DScene::kMaxTrail) {
            gameState.trail[gameState.trailCount++] = {
                gameState.playerPos.x,
                gameState.playerPos.y,
                kPlayerRadius,
                std::clamp(speed * 0.42F, 0.0F, 1.0F),
            };
        } else {
            for (std::size_t i = 0; i + 1U < Survive3DScene::kMaxTrail; ++i) {
                gameState.trail[i] = gameState.trail[i + 1U];
            }
            gameState.trail[Survive3DScene::kMaxTrail - 1U] = {
                gameState.playerPos.x,
                gameState.playerPos.y,
                kPlayerRadius,
                std::clamp(speed * 0.42F, 0.0F, 1.0F),
            };
        }
    }
    for (std::uint32_t i = 0; i < gameState.trailCount; ++i) {
        gameState.trail[i].alpha = std::max(0.0F, gameState.trail[i].alpha - dt * 2.8F);
    }
}

}  // namespace

SurviveState* state(EngineContext& context) {
    auto& states = context.registry().pool<SurviveState>();
    return states.empty() ? nullptr : &states.front();
}

void updateWorldBounds(SurviveState& gameState) {
    const float aspect = gameState.viewportWidth / std::max(1.0F, gameState.viewportHeight);
    if (aspect <= 1.0F) {
        // 竖屏手机与超长折叠外屏：宽度固定 2.0，高度按实际屏幕比例全屏铺满
        gameState.worldHalfW = 1.0F;
        gameState.worldHalfH = std::clamp(1.0F / std::max(aspect, 0.28F), 1.0F, 3.5F);
    } else {
        // 横屏平板：高度固定 2.7，宽度按屏幕比例延伸，等比不变形
        gameState.worldHalfH = 1.35F;
        gameState.worldHalfW = std::clamp(1.35F * aspect, 1.35F, 3.5F);
    }
}

float computePxPerUnit(const SurviveState& gameState) {
    return std::min(
        gameState.viewportWidth / (2.0F * gameState.worldHalfW),
        gameState.viewportHeight / (2.0F * gameState.worldHalfH)
    );
}

float playMinZ(const SurviveState& gameState) {
    return -gameState.worldHalfH + (gameState.safeTopNorm * 2.0F * gameState.worldHalfH) + kPlayerRadius;
}

float playMaxZ(const SurviveState& gameState) {
    return gameState.worldHalfH - (gameState.safeBottomNorm * 2.0F * gameState.worldHalfH) - kPlayerRadius;
}

Vec2 screenPxToWorld(const SurviveState& gameState, float pxX, float pxY) {
    const float pxPerUnit = computePxPerUnit(gameState);
    return {
        (pxX - gameState.viewportWidth * 0.5F) / std::max(pxPerUnit, 1.0F),
        (pxY - gameState.viewportHeight * 0.5F) / std::max(pxPerUnit, 1.0F),
    };
}

void applyPalette(EngineContext& context) {
    for (auto& camera : context.registry().pool<Camera2D>().values()) {
        camera.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        camera.toneMappingExposure = 0.0F;
        // 关闭 3-pass 全屏 Bloom，光晕由解析着色器直接生成，兼顾画质与中低端机帧率
        camera.bloomStrength = 0.0F;
        camera.additiveBlending = false;
        camera.alignWorldToTop = false;
        camera.fillViewport = true;
    }
}

void clearNearbyObstacles(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState) return;
    const float blastDistance = kPlayerRadius * 4.4F;
    const float blastDistanceSquared = blastDistance * blastDistance;
    std::size_t write = 0;
    for (std::size_t i = 0; i < gameState->obstacles.size(); ++i) {
        const auto& obs = gameState->obstacles[i];
        const Vec2 delta = obs.position - gameState->playerPos;
        if (dot(delta, delta) <= blastDistanceSquared) {
            const ObstacleVisual vis = obstacleVisual(gameState->palette, obs.colorIndex, gameState->difficulty);
            spawnBurstParticles(*gameState, obs.position, 6, 0.45F, 1.35F, 0.016F, 0.032F, vis.color, 1.0F);
            continue;
        }
        gameState->obstacles[write++] = obs;
    }
    gameState->obstacles.resize(write);
}

float random(SurviveState& state, float minimum, float maximum) {
    state.randomState ^= state.randomState << 13U;
    state.randomState ^= state.randomState >> 17U;
    state.randomState ^= state.randomState << 5U;
    const float value = static_cast<float>(state.randomState & 0xFFFFFFU) / static_cast<float>(0x1000000U);
    return minimum + value * (maximum - minimum);
}

void pushAudio(
    EngineContext& context,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre,
    float pan,
    float endFreq
) {
    const auto* gameState = state(context);
    if (!gameState || gameState->soundMuted) return;
    context.audioEvents().push(AudioEvent{freq, amp, duration, endFreq, pan, timbre});
}

void fadeAudio(EngineContext& context) {
    context.audioEvents().push(AudioEvent{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, AudioTimbre::Classic});
}

namespace {

// 动态自适应程序化配乐音序器（Dmaj9 -> Bm9 -> Gmaj9 -> A6，随 Warmup / Rush / Storm 演进）
void updateProceduralMusic(EngineContext& context, SurviveState& gameState, float dt) {
    if (gameState.soundMuted) return;

    // 节拍随阶段自然加速：108 -> 122 -> 136 BPM（以八分音符为步进单位）
    const float bpm = gameState.difficulty == DifficultyPhase::Warmup
        ? 108.0F
        : (gameState.difficulty == DifficultyPhase::Rush ? 122.0F : 136.0F);
    const float eighthSec = 30.0F / bpm;

    gameState.musicStepAccum += dt;
    if (gameState.musicStepAccum < eighthSec) return;
    gameState.musicStepAccum -= eighthSec;

    const std::uint32_t step = gameState.musicStep++;
    const std::uint32_t bar = (step / 8U) % 4U;
    const std::uint32_t beatInBar = step % 8U;

    // 4 小节和声进行：Dmaj9 / Bm9 / Gmaj9 / A6
    constexpr std::array<float, 4> kBassRoots{73.42F, 61.74F, 98.00F, 110.00F};
    constexpr std::array<std::array<float, 3>, 4> kPadChords{{
        {293.66F, 369.99F, 440.00F},
        {246.94F, 293.66F, 369.99F},
        {196.00F, 246.94F, 293.66F},
        {220.00F, 277.18F, 329.63F},
    }};
    constexpr std::array<std::array<float, 8>, 4> kArpNotes{{
        {587.33F, 0.0F, 739.99F, 880.00F, 659.25F, 0.0F, 880.00F, 739.99F},
        {493.88F, 0.0F, 587.33F, 739.99F, 659.25F, 0.0F, 739.99F, 587.33F},
        {392.00F, 0.0F, 493.88F, 587.33F, 739.99F, 0.0F, 587.33F, 493.88F},
        {440.00F, 0.0F, 554.37F, 659.25F, 880.00F, 0.0F, 659.25F, 554.37F},
    }};

    // 1. 每小节第 1 拍铺入温润立体声氛围和弦 Pad
    if (beatInBar == 0U) {
        const float padDur = eighthSec * 7.8F;
        const float padAmp = gameState.difficulty == DifficultyPhase::Storm ? 0.036F : 0.042F;
        pushAudio(context, kPadChords[bar][0], padAmp, padDur, AudioTimbre::Pad, -0.30F);
        pushAudio(context, kPadChords[bar][1], padAmp * 0.90F, padDur, AudioTimbre::Pad, 0.0F);
        pushAudio(context, kPadChords[bar][2], padAmp * 0.82F, padDur, AudioTimbre::Pad, 0.30F);
    }

    // 2. 低音呼吸脉冲：Warmup 柔和稳步，Rush/Storm 切分推进
    const bool playBass = (beatInBar == 0U || beatInBar == 4U)
        || (gameState.difficulty != DifficultyPhase::Warmup && (beatInBar == 3U || beatInBar == 6U));
    if (playBass) {
        const float bassAmp = (beatInBar == 0U) ? 0.095F : 0.068F;
        const float bassDur = eighthSec * (beatInBar == 0U ? 1.8F : 1.15F);
        pushAudio(context, kBassRoots[bar], bassAmp, bassDur, AudioTimbre::Bass, 0.0F);
    }

    // 3. 光学晶体钟旋律分解和弦（立体声左右轻摆）
    const float arpFreq = kArpNotes[bar][beatInBar];
    if (arpFreq > 0.0F) {
        const bool sparseWarmup = gameState.difficulty == DifficultyPhase::Warmup && (beatInBar == 3U || beatInBar == 7U);
        if (!sparseWarmup) {
            const float pan = (beatInBar % 2U == 0U) ? -0.32F : 0.32F;
            const float octMult = (gameState.difficulty == DifficultyPhase::Storm && beatInBar == 4U) ? 2.0F : 1.0F;
            const float bellAmp = gameState.difficulty == DifficultyPhase::Storm ? 0.046F : 0.036F;
            pushAudio(context, arpFreq * octMult, bellAmp, eighthSec * 1.95F, AudioTimbre::Bell, pan);
        }
    }

    // 4. Rush / Storm 玻璃微敲击节拍脉冲
    if (gameState.difficulty != DifficultyPhase::Warmup) {
        const bool playTick = (beatInBar % 2U == 1U)
            || (gameState.difficulty == DifficultyPhase::Storm && beatInBar == 6U);
        if (playTick) {
            const float tickFreq = (beatInBar == 3U || beatInBar == 7U) ? 3400.0F : 2500.0F;
            const float tickAmp = gameState.difficulty == DifficultyPhase::Storm ? 0.030F : 0.020F;
            pushAudio(context, tickFreq, tickAmp, 0.038F, AudioTimbre::Tick, (beatInBar % 4U == 1U) ? -0.22F : 0.22F);
        }
    }

    // 5. 最后 3 秒冲刺倒数晶体提示音（27s / 28s / 29s）
    const int secInt = static_cast<int>(gameState.elapsedSeconds);
    if (secInt >= 27 && secInt <= 29 && secInt != gameState.lastCountdownTick) {
        gameState.lastCountdownTick = secInt;
        const float chimeFreq = secInt == 27 ? 880.0F : (secInt == 28 ? 987.77F : 1174.66F);
        pushAudio(context, chimeFreq, 0.085F, 0.24F, AudioTimbre::Bell, 0.0F);
    }
}

}  // namespace

void addRipple(SurviveState& gameState, Vec2 pos, float kind) {
    auto& slot = gameState.ripples[gameState.rippleCursor % Survive3DScene::kMaxRipples];
    slot.x = pos.x;
    slot.z = pos.y;
    slot.ageSeconds = 0.0F;
    slot.kind = kind;
    ++gameState.rippleCursor;
}

void addFilament(SurviveState& gameState, Vec2 a, Vec2 b) {
    auto& slot = gameState.filaments[gameState.filamentCursor % Survive3DScene::kMaxFilaments];
    slot.x0 = a.x;
    slot.z0 = a.y;
    slot.x1 = b.x;
    slot.z1 = b.y;
    slot.alpha = 1.0F;
    ++gameState.filamentCursor;
}

void spawnBurstParticles(
    SurviveState& gameState,
    Vec2 origin,
    int count,
    float speedMin,
    float speedMax,
    float sizeMin,
    float sizeMax,
    const std::array<float, 4>& color,
    float kind,
    bool homeToPlayer
) {
    for (int i = 0; i < count; ++i) {
        if (gameState.particles.size() >= kMaxParticles) break;
        const float angle = random(gameState, 0.0F, 6.2831853F);
        const float spd = random(gameState, speedMin, speedMax);
        SimParticle pt{};
        pt.position = origin;
        pt.velocity = {std::cos(angle) * spd, std::sin(angle) * spd};
        pt.size = random(gameState, sizeMin, sizeMax);
        pt.age = 0.0F;
        pt.lifetime = homeToPlayer ? random(gameState, 0.30F, 0.48F) : random(gameState, 0.36F, 0.72F);
        pt.r = color[0];
        pt.g = color[1];
        pt.b = color[2];
        pt.kind = kind;
        pt.homeToPlayer = homeToPlayer;
        gameState.particles.push_back(pt);
    }
}

void initDemoOrbs(SurviveState& gameState) {
    constexpr std::array<float, 6> radii{0.48F, 0.72F, 0.86F, 0.60F, 0.78F, 0.40F};
    constexpr std::array<float, 6> tilts{0.92F, 1.12F, 1.24F, 1.05F, 1.18F, 0.86F};
    constexpr std::array<float, 6> speeds{0.34F, -0.26F, 0.20F, -0.32F, 0.24F, -0.40F};
    constexpr std::array<float, 6> sizes{0.054F, 0.068F, 0.048F, 0.060F, 0.044F, 0.042F};
    for (std::size_t i = 0; i < gameState.demoOrbs.size(); ++i) {
        gameState.demoOrbs[i] = {
            radii[i],
            tilts[i],
            static_cast<float>(i) * 1.0472F,
            speeds[i],
            sizes[i],
            static_cast<std::uint32_t>(i),
        };
    }
}

void simulationSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;

    gameState->visualTime += deltaSeconds;
    gameState->overlayDim += (gameState->targetOverlayDim - gameState->overlayDim) * std::min(1.0F, deltaSeconds * 11.0F);

    if (gameState->phase != GamePhase::Paused) {
        gameState->cameraTrauma = std::max(0.0F, gameState->cameraTrauma - deltaSeconds * 2.4F);
        gameState->phasePulse = std::max(0.0F, gameState->phasePulse - deltaSeconds * 1.35F);
        gameState->chargeFlash = std::max(0.0F, gameState->chargeFlash - deltaSeconds * 2.8F);
        const float targetTouch = (gameState->phase == GamePhase::Playing && gameState->pointerDown) ? 1.0F : 0.0F;
        gameState->touchActive += (targetTouch - gameState->touchActive) * std::min(1.0F, deltaSeconds * 16.0F);

        for (auto& rip : gameState->ripples) {
            if (rip.ageSeconds >= 0.0F) {
                rip.ageSeconds += deltaSeconds;
                const float maxAge = rip.kind > 2.5F ? 4.0F : (rip.kind > 0.5F ? 0.95F : 0.72F);
                if (rip.ageSeconds > maxAge) rip.ageSeconds = -1.0F;
            }
        }
        for (auto& fil : gameState->filaments) {
            if (fil.alpha > 0.0F) fil.alpha = std::max(0.0F, fil.alpha - deltaSeconds * 5.2F);
        }
        updateParticles(*gameState, deltaSeconds);
    }

    if (gameState->phase == GamePhase::Idle) {
        for (auto& demo : gameState->demoOrbs) {
            demo.angle += demo.angularSpeed * deltaSeconds;
        }
        const float restZ = std::clamp(gameState->worldHalfH * 0.34F, 0.35F, playMaxZ(*gameState) - 0.12F);
        gameState->playerPos = {
            std::sin(gameState->visualTime * 0.9F) * 0.04F,
            restZ + std::cos(gameState->visualTime * 1.35F) * 0.025F,
        };
        gameState->playerTarget = gameState->playerPos;
        gameState->playerVel = {};
        return;
    }

    if (gameState->phase == GamePhase::Win) {
        gameState->winProgress = std::min(1.0F, gameState->winProgress + deltaSeconds * 0.72F);
        const float waveR = gameState->winProgress * 2.6F;
        std::size_t write = 0;
        for (std::size_t i = 0; i < gameState->obstacles.size(); ++i) {
            const auto& obs = gameState->obstacles[i];
            const float dist = std::hypot(obs.position.x, obs.position.y + 0.06F);
            if (dist <= waveR) {
                const ObstacleVisual vis = obstacleVisual(gameState->palette, obs.colorIndex, gameState->difficulty);
                spawnBurstParticles(*gameState, obs.position, 5, 0.12F, 0.45F, 0.015F, 0.032F, vis.color, 2.0F);
                continue;
            }
            gameState->obstacles[write++] = obs;
        }
        gameState->obstacles.resize(write);
        return;
    }

    if (gameState->phase != GamePhase::Playing) return;

    float simDt = deltaSeconds;
    if (gameState->hitStopTimer > 0.0F) {
        gameState->hitStopTimer = std::max(0.0F, gameState->hitStopTimer - deltaSeconds);
        simDt = deltaSeconds * 0.35F;
    }

    // 1. 回合计时与三阶段演化 + 自适应程序配乐
    gameState->elapsedSeconds = std::min(kGameDuration, gameState->elapsedSeconds + simDt);
    gameState->spawnSeconds += simDt;
    gameState->invincibleSeconds = std::max(0.0F, gameState->invincibleSeconds - simDt);
    gameState->nearMissSoundCooldown = std::max(0.0F, gameState->nearMissSoundCooldown - simDt);
    updateProceduralMusic(context, *gameState, simDt);

    const auto nextDifficulty = gameState->elapsedSeconds < 10.0F
        ? DifficultyPhase::Warmup
        : (gameState->elapsedSeconds < 20.0F ? DifficultyPhase::Rush : DifficultyPhase::Storm);
    if (nextDifficulty != gameState->difficulty) {
        gameState->difficulty = nextDifficulty;
        gameState->phasePulse = 1.0F;
        addRipple(*gameState, {0.0F, -0.04F}, 2.0F);
        pushAudio(context, 587.33F, 0.11F, 0.34F, AudioTimbre::Bell, -0.28F);
        pushAudio(context, 880.00F, 0.11F, 0.42F, AudioTimbre::Bell, 0.28F);
    }
    const float targetDiffBlend = static_cast<float>(gameState->difficulty);
    gameState->difficultyBlend += (targetDiffBlend - gameState->difficultyBlend) * std::min(1.0F, deltaSeconds * 3.0F);

    if (gameState->elapsedSeconds >= kGameDuration) {
        gameState->phase = GamePhase::Win;
        gameState->dangerLevel = 0.0F;
        gameState->invincibleSeconds = 0.0F;
        gameState->winProgress = 0.02F;
        gameState->pending.clear();
        fadeAudio(context);
        pushAudio(context, 293.66F, 0.09F, 1.20F, AudioTimbre::Pad, 0.0F);
        pushAudio(context, 587.33F, 0.13F, 0.55F, AudioTimbre::Bell, -0.35F);
        pushAudio(context, 739.99F, 0.13F, 0.65F, AudioTimbre::Bell, -0.10F);
        pushAudio(context, 880.00F, 0.14F, 0.78F, AudioTimbre::Bell, 0.15F);
        pushAudio(context, 1318.51F, 0.13F, 0.95F, AudioTimbre::Bell, 0.35F);
        return;
    }

    // 2. 玩家平滑跟手移动
    const Vec2 previousPos = gameState->playerPos;
    const Vec2 clampedTarget{
        std::clamp(gameState->playerTarget.x, -gameState->worldHalfW + kPlayerRadius, gameState->worldHalfW - kPlayerRadius),
        std::clamp(gameState->playerTarget.y, playMinZ(*gameState), playMaxZ(*gameState)),
    };
    const float follow = 1.0F - std::exp(-52.0F * deltaSeconds);
    gameState->playerPos += (clampedTarget - gameState->playerPos) * follow;
    const Vec2 stepDelta = gameState->playerPos - previousPos;
    gameState->playerVel = simDt > 0.0001F ? (stepDelta / simDt) : Vec2{};
    updateTrail(*gameState, deltaSeconds);

    // 3. 边缘预警队列转入场上障碍物
    std::size_t pendingWrite = 0;
    for (std::size_t i = 0; i < gameState->pending.size(); ++i) {
        auto& item = gameState->pending[i];
        item.remaining -= simDt;
        if (item.remaining <= 0.0F) {
            ActiveObstacle obs{};
            obs.position = item.entryPos - item.inwardNormal * (item.radius * 1.15F);
            obs.velocity = item.velocity;
            obs.radius = item.radius;
            obs.type = item.type;
            obs.colorIndex = item.colorIndex;
            obs.style = item.style;
            obs.alpha = 1.0F;
            gameState->obstacles.push_back(obs);
        } else {
            gameState->pending[pendingWrite++] = item;
        }
    }
    gameState->pending.resize(pendingWrite);

    // 4. 障碍物全屏运动与离场回收
    const float hw = gameState->worldHalfW;
    const float hh = gameState->worldHalfH;
    std::size_t obsWrite = 0;
    for (std::size_t i = 0; i < gameState->obstacles.size(); ++i) {
        auto& obs = gameState->obstacles[i];
        obs.pulse = std::max(0.0F, obs.pulse - deltaSeconds * 4.0F);
        Vec2 pos = obs.position + obs.velocity * simDt;
        const float r = obs.radius;
        const bool leftScreen = [&] {
            switch (obs.type) {
                case ObstacleType::TopFall: return pos.y - r > hh + 0.08F;
                case ObstacleType::BottomRise: return pos.y + r < -hh - 0.08F;
                case ObstacleType::LeftFly: return pos.x - r > hw + 0.08F;
                case ObstacleType::RightFly: return pos.x + r < -hw - 0.08F;
            }
            return false;
        }();
        if (leftScreen) continue;

        const float clampedX = std::clamp(pos.x, -hw + r, hw - r);
        const float clampedY = std::clamp(pos.y, -hh + r, hh - r);
        if (clampedX != pos.x && isVertical(obs.type)) obs.velocity.x = -obs.velocity.x;
        if (clampedY != pos.y && !isVertical(obs.type)) obs.velocity.y = -obs.velocity.y;
        obs.position = {clampedX, clampedY};
        gameState->obstacles[obsWrite++] = obs;
    }
    gameState->obstacles.resize(obsWrite);

    // 5. 刷怪节拍
    const float diff = difficultyFactor(*gameState);
    const int frames = std::clamp(static_cast<int>(28.0F - diff * 22.0F), 6, 28);
    const float interval = static_cast<float>(frames) / 60.0F;
    while (gameState->spawnSeconds >= interval) {
        gameState->spawnSeconds -= interval;
        spawnObstacleWave(*gameState);
    }

    // 6. 连续防穿透碰撞 + 近身闪避 + 危险度
    float nearestGap = 0.0F;
    bool hasObstacle = false;
    bool hitThisStep = false;
    Vec2 hitPoint{};

    for (auto& obs : gameState->obstacles) {
        const float safeRadius = kPlayerRadius + obs.radius;
        const float segDistSq = pointToSegmentDistanceSquared(obs.position, previousPos, gameState->playerPos);
        if (segDistSq < safeRadius * safeRadius) {
            obs.didCollide = true;
            if (gameState->invincibleSeconds <= 0.0F && !hitThisStep) {
                hitThisStep = true;
                hitPoint = (gameState->playerPos + obs.position) * 0.5F;
            }
            continue;
        }

        const Vec2 delta = gameState->playerPos - obs.position;
        const float distSq = dot(delta, delta);
        const float gap = distSq - safeRadius * safeRadius;
        nearestGap = hasObstacle ? std::min(nearestGap, gap) : gap;
        hasObstacle = true;

        const float nearMissRadius = safeRadius * 1.36F;
        if (obs.didNearMiss || obs.didCollide || distSq >= nearMissRadius * nearMissRadius) continue;
        obs.didNearMiss = true;
        if (gameState->invincibleSeconds > 0.0F) continue;

        ++gameState->nearMissCount;
        ++gameState->nearMissCharge;
        obs.pulse = 1.0F;
        gameState->chargeFlash = 1.0F;

        const Vec2 mid = (gameState->playerPos + obs.position) * 0.5F;
        addFilament(*gameState, gameState->playerPos, obs.position);
        addRipple(*gameState, mid, 0.0F);
        spawnBurstParticles(
            *gameState,
            mid,
            7,
            0.35F,
            0.95F,
            0.014F,
            0.026F,
            gameState->palette.primaryContainer,
            0.0F,
            /*homeToPlayer=*/true
        );

        const float spatialPan = std::clamp(mid.x / std::max(gameState->worldHalfW, 0.5F), -0.75F, 0.75F);
        if (gameState->nearMissCharge >= 3U) {
            if (gameState->shieldCount < 2U) {
                ++gameState->shieldCount;
                addRipple(*gameState, gameState->playerPos, 1.0F);
                pushAudio(context, 587.33F, 0.13F, 0.26F, AudioTimbre::Bell, -0.35F);
                pushAudio(context, 880.00F, 0.13F, 0.34F, AudioTimbre::Bell, 0.0F);
                pushAudio(context, 1174.66F, 0.12F, 0.44F, AudioTimbre::Bell, 0.35F);
            }
            gameState->nearMissCharge = gameState->shieldCount >= 2U ? 0U : gameState->nearMissCharge - 3U;
        } else if (gameState->nearMissSoundCooldown <= 0.0F) {
            const float pitch = gameState->nearMissCharge == 1U ? 659.25F : 739.99F;
            pushAudio(context, pitch, 0.12F, 0.20F, AudioTimbre::Bell, spatialPan);
            gameState->nearMissSoundCooldown = 0.14F;
        }
    }

    gameState->dangerLevel = hasObstacle
        ? std::clamp(1.0F - nearestGap / (kPlayerRadius * kPlayerRadius * 11.0F), 0.0F, 1.0F)
        : 0.0F;

    if (hitThisStep) {
        const float hitPan = std::clamp(hitPoint.x / std::max(gameState->worldHalfW, 0.5F), -0.65F, 0.65F);
        if (gameState->shieldCount > 0U) {
            --gameState->shieldCount;
            gameState->invincibleSeconds = 1.15F;
            gameState->hitStopTimer = 0.085F;
            gameState->cameraTrauma = 0.70F;
            addRipple(*gameState, gameState->playerPos, 1.0F);
            spawnBurstParticles(
                *gameState,
                gameState->playerPos,
                24,
                0.75F,
                2.15F,
                0.018F,
                0.038F,
                gameState->palette.primaryContainer,
                1.0F
            );
            clearNearbyObstacles(context);
            ++gameState->hapticSequence;
            gameState->hapticStrength = 0.65F;
            pushAudio(context, 260.0F, 0.22F, 0.26F, AudioTimbre::Impact, hitPan, 88.0F);
            pushAudio(context, 880.0F, 0.11F, 0.30F, AudioTimbre::Bell, -hitPan * 0.5F);
        } else {
            gameState->phase = GamePhase::GameOver;
            gameState->dangerLevel = 1.0F;
            gameState->pointerDown = false;
            gameState->cameraTrauma = 0.85F;
            addRipple(*gameState, hitPoint, 3.0F);
            spawnBurstParticles(
                *gameState,
                hitPoint,
                18,
                0.55F,
                1.75F,
                0.016F,
                0.034F,
                gameState->palette.player,
                1.0F
            );
            ++gameState->hapticSequence;
            gameState->hapticStrength = 1.0F;
            fadeAudio(context);
            pushAudio(context, 220.0F, 0.22F, 0.38F, AudioTimbre::Impact, hitPan, 82.4F);
            pushAudio(context, 369.99F, 0.10F, 0.34F, AudioTimbre::Bell, hitPan, 293.66F);
        }
    }
}

void renderSceneSystem(EngineContext& context, float) {
    const auto* gameState = state(context);
    if (!gameState) return;
    auto* scene = context.registry().get<Survive3DScene>(gameState->sceneEntity);
    if (!scene) return;

    const auto& pal = gameState->palette;
    scene->time = gameState->visualTime;
    scene->progress = std::clamp(gameState->elapsedSeconds / kGameDuration, 0.0F, 1.0F);
    scene->dangerLevel = gameState->dangerLevel;
    scene->invincibleRatio = std::clamp(gameState->invincibleSeconds / 1.15F, 0.0F, 1.0F);
    scene->difficultyBlend = gameState->difficultyBlend;
    scene->phasePulse = gameState->phasePulse;
    scene->winProgress = gameState->winProgress;
    scene->isDarkTheme = pal.isDarkTheme;
    scene->overlayDim = gameState->overlayDim;
    scene->transparentBackground = true;

    scene->worldHalfW = gameState->worldHalfW;
    scene->worldHalfH = gameState->worldHalfH;
    scene->dialCenterZ = -0.04F;
    scene->dialRadius = std::min(gameState->worldHalfW * 0.72F, gameState->worldHalfH * 0.56F);
    // 仅在最顶部状态栏区极轻柔渐隐，保持全屏沉浸体验
    scene->topFeatherZ = -gameState->worldHalfH + gameState->safeTopNorm * 0.55F * (2.0F * gameState->worldHalfH);

    const float shakeAmp = gameState->cameraTrauma * gameState->cameraTrauma * 0.055F;
    scene->shakeX = std::sin(gameState->visualTime * 68.0F) * shakeAmp;
    scene->shakeZ = std::cos(gameState->visualTime * 59.0F) * shakeAmp;

    scene->playerX = gameState->playerPos.x;
    scene->playerZ = gameState->playerPos.y;
    scene->playerRadius = kPlayerRadius;
    scene->playerVx = gameState->playerVel.x;
    scene->playerVz = gameState->playerVel.y;
    scene->shieldCount = static_cast<int>(gameState->shieldCount);
    scene->nearMissCharge = static_cast<int>(gameState->nearMissCharge);
    scene->chargeFlash = gameState->chargeFlash;
    scene->touchActive = gameState->touchActive;

    scene->primaryContainer = pal.primaryContainer;
    scene->onPrimaryContainer = pal.onPrimaryContainer;
    scene->tertiaryContainer = pal.tertiaryContainer;
    scene->onTertiaryContainer = pal.onTertiaryContainer;
    scene->onNeutralContainer = pal.onNeutralContainer;
    scene->onErrorContainer = pal.onErrorContainer;
    scene->playerColor = pal.player;
    scene->surfaceColor = pal.surface;

    scene->trailCount = gameState->trailCount;
    scene->trail = gameState->trail;
    scene->filaments = gameState->filaments;

    // 紧缩活跃涟漪数组，着色器严格按 rippleCount 迭代
    std::uint32_t activeRipples = 0U;
    for (const auto& rip : gameState->ripples) {
        if (rip.ageSeconds >= 0.0F && activeRipples < Survive3DScene::kMaxRipples) {
            scene->ripples[activeRipples++] = rip;
        }
    }
    scene->rippleCount = activeRipples;

    // 紧缩活跃边缘预警数组，着色器严格按 telegraphCount 迭代
    std::uint32_t activeTelegraphs = 0U;
    for (const auto& p : gameState->pending) {
        if (activeTelegraphs >= Survive3DScene::kMaxTelegraphs) break;
        const float ratio = 1.0F - std::clamp(p.remaining / std::max(p.duration, 0.01F), 0.0F, 1.0F);
        const float inten = std::sin(ratio * 3.14159265F);
        if (inten > 0.01F) {
            scene->telegraphs[activeTelegraphs++] = {
                p.entryPos.x,
                p.entryPos.y,
                p.inwardNormal.x,
                p.inwardNormal.y,
                inten,
            };
        }
    }
    scene->telegraphCount = activeTelegraphs;

    const float orbOverlayFade = 1.0F - gameState->overlayDim * 0.52F;
    scene->orbs.clear();
    if (gameState->phase == GamePhase::Idle) {
        scene->orbs.reserve(gameState->demoOrbs.size());
        for (const auto& demo : gameState->demoOrbs) {
            const ObstacleVisual vis = obstacleVisual(pal, demo.colorIndex, DifficultyPhase::Warmup);
            const float x = std::cos(demo.angle) * demo.orbitRadius;
            const float z = scene->dialCenterZ + std::sin(demo.angle) * demo.orbitRadius * demo.orbitTilt;
            scene->orbs.push_back(SurviveOrb3D{
                x, z, demo.radius,
                -std::sin(demo.angle) * demo.angularSpeed * demo.orbitRadius,
                std::cos(demo.angle) * demo.angularSpeed * demo.orbitRadius * demo.orbitTilt,
                3.0F, 0.0F, 0.78F,
                vis.color, vis.accentColor,
            });
        }
    } else {
        scene->orbs.reserve(gameState->obstacles.size());
        for (const auto& obs : gameState->obstacles) {
            const ObstacleVisual vis = obstacleVisual(pal, obs.colorIndex, gameState->difficulty);
            scene->orbs.push_back(SurviveOrb3D{
                obs.position.x, obs.position.y, obs.radius,
                obs.velocity.x, obs.velocity.y,
                obs.style, obs.pulse, obs.alpha * orbOverlayFade,
                vis.color, vis.accentColor,
            });
        }
    }

    scene->particles.clear();
    scene->particles.reserve(gameState->particles.size());
    for (const auto& pt : gameState->particles) {
        const float life = 1.0F - std::clamp(pt.age / std::max(pt.lifetime, 0.01F), 0.0F, 1.0F);
        scene->particles.push_back(SurviveParticle3D{
            pt.position.x,
            pt.position.y,
            pt.size * (0.45F + 0.55F * life),
            life * 0.92F,
            pt.r, pt.g, pt.b, pt.kind,
        });
    }
}

void snapshotSystem(EngineContext& context, float) {
    const auto* gameState = state(context);
    if (!gameState) return;
    StateSnapshot snapshot{};
    snapshot.eventSequence = gameState->hapticSequence;
    snapshot.eventStrength = gameState->hapticStrength;
    snapshot.integers[0] = static_cast<std::uint32_t>(gameState->phase);
    snapshot.integers[1] = gameState->shieldCount;
    snapshot.integers[2] = gameState->nearMissCount;
    snapshot.integers[3] = gameState->nearMissCharge;
    snapshot.integers[4] = static_cast<std::uint32_t>(gameState->difficulty);
    snapshot.floats[0] = gameState->elapsedSeconds;
    snapshot.floats[1] = gameState->dangerLevel;
    snapshot.floats[2] = gameState->invincibleSeconds;
    context.snapshots().publish(snapshot);
}

}  // namespace onebox::survive30s
