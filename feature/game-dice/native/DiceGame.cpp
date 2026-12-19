#include "DiceGame.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <random>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/math/Math3D.hpp"

namespace onebox::dice {
namespace {

constexpr std::uint32_t kDiceCmdSetCount = 256U;
constexpr std::uint32_t kDiceCmdRoll = 257U;
constexpr std::uint32_t kDiceCmdTheme = 258U;
constexpr std::uint32_t kDiceCmdViewport = 259U;

constexpr float kGravity = -34.0F;
constexpr float kRestitutionFloor = 0.44F;
constexpr float kFrictionFloor = 0.50F;
constexpr float kRestitutionWall = 0.56F;
constexpr float kRestitutionDice = 0.52F;
constexpr float kFovDegrees = 38.0F;
constexpr float kMaxRollDuration = 3.2F;

struct PlayBounds {
    Vec3 cameraPos{0.0F, 12.5F, 5.0F};
    Vec3 cameraTarget{0.0F, 0.1F, -0.05F};
    float halfX = 1.75F;
    float zMin = -1.95F;
    float zMax = 1.85F;
};

struct DieBody {
    Vec3 position{0.0F, 0.58F, 0.0F};
    Vec3 velocity{};
    Quat orientation{};
    Vec3 angularVelocity{};
    float halfSize = 0.58F;
    float audioCooldown = 0.0F;
    float highlightBoost = 0.0F;
    int topValue = 1;
    bool settled = true;
};

struct DicePalette {
    std::array<float, 4> tableColor{0.945F, 0.948F, 0.968F, 1.0F};
    std::array<float, 4> accentColor{0.34F, 0.47F, 0.84F, 1.0F};
    std::array<float, 4> bodyColor{0.985F, 0.978F, 0.955F, 1.0F};
    std::array<float, 4> pipColor{0.13F, 0.15F, 0.21F, 1.0F};
    std::array<float, 4> redPipColor{0.85F, 0.20F, 0.23F, 1.0F};
    float isDarkTheme = 0.0F;
};

struct DiceWorldState {
    std::uint32_t diceCount = 1U;
    float viewAspect = 0.46F;
    std::array<DieBody, Dice3DScene::kMaxDice> bodies{};
    DicePalette palette{};
    std::uint32_t randomState = 0x9E3779B9U;

    bool isRolling = false;
    bool hasPublishedInitial = false;
    float rollElapsed = 0.0F;
    float idleTime = 0.0F;
    std::uint32_t rollGeneration = 0U;

    std::uint32_t hapticSequence = 0U;
    float hapticStrength = 0.0F;
    float hapticCooldown = 0.0F;

    // Pointer swipe-to-throw tracking
    bool pointerActive = false;
    float pointerDownX = 0.0F;
    float pointerDownY = 0.0F;
    float pointerLastX = 0.0F;
    float pointerLastY = 0.0F;
    float pointerStartTime = 0.0F;
};

float readFloat(const Command& command, std::size_t offset) {
    float value = 0.0F;
    if (command.payloadSize >= offset + sizeof(float)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(float));
    }
    return value;
}

std::uint32_t readU32(const Command& command, std::size_t offset) {
    std::uint32_t value = 0U;
    if (command.payloadSize >= offset + sizeof(value)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(value));
    }
    return value;
}

std::array<float, 4> readArgbColor(const Command& command, std::size_t offset) {
    const std::uint32_t argb = readU32(command, offset);
    return {
        static_cast<float>((argb >> 16U) & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 8U) & 0xFFU) / 255.0F,
        static_cast<float>(argb & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 24U) & 0xFFU) / 255.0F,
    };
}

float nextRandom01(DiceWorldState& state) {
    std::uint32_t x = state.randomState;
    x ^= x << 13U;
    x ^= x >> 17U;
    x ^= x << 5U;
    state.randomState = x;
    return static_cast<float>(x & 0x00FFFFFFU) / static_cast<float>(0x01000000U);
}

float nextRandomRange(DiceWorldState& state, float minValue, float maxValue) {
    return minValue + (maxValue - minValue) * nextRandom01(state);
}

PlayBounds computeBounds(float rawAspect) {
    const float aspect = std::clamp(rawAspect, 0.36F, 2.2F);
    const float camY = 11.2F + std::max(0.0F, 0.62F - aspect) * 9.0F;
    const float camZ = camY * 0.40F;
    const Vec3 cameraPos{0.0F, camY, camZ};
    const Vec3 cameraTarget{0.0F, 0.1F, -0.05F};

    const Vec3 delta = cameraPos - cameraTarget;
    const float dist = delta.length();
    constexpr float kTanHalfFov = 0.3443276F; // tan(38deg / 2)
    const float halfH = dist * kTanHalfFov;
    const float halfW = halfH * aspect;

    PlayBounds bounds{};
    bounds.cameraPos = cameraPos;
    bounds.cameraTarget = cameraTarget;
    bounds.halfX = std::clamp(halfW * 0.84F, 1.15F, 3.0F);
    bounds.zMin = -halfH * 0.42F;
    bounds.zMax = halfH * 0.40F;
    return bounds;
}

float halfSizeForCount(std::uint32_t count, float safeHalfX) {
    float base = 0.44F;
    if (count <= 1U) base = 0.68F;
    else if (count <= 2U) base = 0.58F;
    else if (count <= 4U) base = 0.50F;
    const float maxAllowed = (count <= 2U) ? (safeHalfX * 0.40F) : (safeHalfX * 0.28F);
    return std::clamp(base, 0.34F, maxAllowed);
}

void clampDieInsideBounds(DieBody& die, const PlayBounds& bounds) {
    const float margin = die.halfSize * 1.35F;
    const float maxX = std::max(0.15F, bounds.halfX - margin);
    const float minZ = bounds.zMin + margin;
    const float maxZ = std::max(minZ, bounds.zMax - margin);
    die.position.x = std::clamp(die.position.x, -maxX, maxX);
    die.position.z = std::clamp(die.position.z, minZ, maxZ);
    if (die.position.y < die.halfSize) die.position.y = die.halfSize;
}

// Local face normals matching GlRenderer fragment shader:
// +Y=1, -Y=6, +Z=2, -Z=5, +X=3, -X=4
struct FaceNormalEntry {
    Vec3 localNormal;
    int value;
};

constexpr std::array<FaceNormalEntry, 6> kFaceNormals{{
    {{ 0.0F,  1.0F,  0.0F}, 1},
    {{ 0.0F, -1.0F,  0.0F}, 6},
    {{ 0.0F,  0.0F,  1.0F}, 2},
    {{ 0.0F,  0.0F, -1.0F}, 5},
    {{ 1.0F,  0.0F,  0.0F}, 3},
    {{-1.0F,  0.0F,  0.0F}, 4},
}};

int computeTopFaceValue(Quat orientation, Vec3& outBestWorldNormal) {
    float bestDot = -2.0F;
    int bestValue = 1;
    outBestWorldNormal = {0.0F, 1.0F, 0.0F};
    for (const auto& entry : kFaceNormals) {
        const Vec3 worldN = orientation.rotate(entry.localNormal);
        if (worldN.y > bestDot) {
            bestDot = worldN.y;
            bestValue = entry.value;
            outBestWorldNormal = worldN;
        }
    }
    return bestValue;
}

Quat orientationForFaceUp(int value, float yawRadians) {
    Quat base{};
    switch (value) {
        case 1: base = {1.0F, 0.0F, 0.0F, 0.0F}; break;
        case 6: base = Quat::fromAxisAngle({1.0F, 0.0F, 0.0F}, 3.14159265F); break;
        case 2: base = Quat::fromAxisAngle({1.0F, 0.0F, 0.0F}, -1.5707963F); break;
        case 5: base = Quat::fromAxisAngle({1.0F, 0.0F, 0.0F}, 1.5707963F); break;
        case 3: base = Quat::fromAxisAngle({0.0F, 0.0F, 1.0F}, 1.5707963F); break;
        case 4: base = Quat::fromAxisAngle({0.0F, 0.0F, 1.0F}, -1.5707963F); break;
        default: break;
    }
    return (Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, yawRadians) * base).normalized();
}

DiceWorldState* worldState(EngineContext& context) {
    auto& pool = context.registry().pool<DiceWorldState>();
    return pool.empty() ? nullptr : &pool.front();
}

void emitClack(
    EngineContext& context,
    DiceWorldState& state,
    DieBody& die,
    float impactSpeed,
    bool isDieToDie
) {
    if (die.audioCooldown > 0.0F || impactSpeed < 0.9F) return;
    die.audioCooldown = 0.036F;

    const float norm = std::clamp((impactSpeed - 0.8F) / 11.0F, 0.0F, 1.0F);
    const float baseFreq = isDieToDie
        ? nextRandomRange(state, 1480.0F, 2180.0F)
        : nextRandomRange(state, 760.0F, 1280.0F);
    const float amp = 0.025F + norm * (isDieToDie ? 0.14F : 0.17F);
    const float dur = isDieToDie ? 0.022F : (0.026F + (1.0F - norm) * 0.014F);
    context.audioEvents().push({baseFreq, amp, dur});
    // Subtle overtone click for woody/acrylic crispness
    context.audioEvents().push({baseFreq * 1.62F, amp * 0.45F, dur * 0.7F});

    if (state.hapticCooldown <= 0.0F && impactSpeed > 2.4F) {
        state.hapticCooldown = 0.045F;
        ++state.hapticSequence;
        state.hapticStrength = std::clamp(0.16F + norm * 0.65F, 0.16F, 0.85F);
    }
}

void arrangeDiceIdle(DiceWorldState& state, bool dropIn) {
    const std::uint32_t count = std::clamp<std::uint32_t>(state.diceCount, 1U, Dice3DScene::kMaxDice);
    const PlayBounds bounds = computeBounds(state.viewAspect);
    const float h = halfSizeForCount(count, bounds.halfX);
    const float maxSpacingX = (count <= 2U) ? (bounds.halfX * 0.95F) : ((bounds.halfX - h * 1.35F) * 0.96F);
    const float spacing = std::min(h * 2.45F, maxSpacingX);

    const int cols = (count <= 3U) ? static_cast<int>(count) : 3;
    const int rows = (static_cast<int>(count) + cols - 1) / cols;

    for (std::uint32_t i = 0; i < count; ++i) {
        const int r = static_cast<int>(i) / cols;
        const int c = static_cast<int>(i) % cols;
        const int colsInRow = (r == rows - 1) ? (static_cast<int>(count) - r * cols) : cols;
        const float x = (static_cast<float>(c) - static_cast<float>(colsInRow - 1) * 0.5F) * spacing;
        const float z = (static_cast<float>(r) - static_cast<float>(rows - 1) * 0.5F) * spacing - 0.05F;

        auto& die = state.bodies[i];
        die.halfSize = h;
        die.position = {x, dropIn ? (h + 1.25F + static_cast<float>(i) * 0.20F) : h, z};
        clampDieInsideBounds(die, bounds);
        die.velocity = dropIn ? Vec3{nextRandomRange(state, -0.5F, 0.5F), -1.0F, nextRandomRange(state, -0.5F, 0.5F)} : Vec3{};
        const int face = static_cast<int>((i % 6U) + 1U);
        const float yaw = nextRandomRange(state, -0.35F, 0.35F);
        die.orientation = orientationForFaceUp(face, yaw);
        die.angularVelocity = dropIn
            ? Vec3{nextRandomRange(state, -3.0F, 3.0F), nextRandomRange(state, -2.5F, 2.5F), nextRandomRange(state, -3.0F, 3.0F)}
            : Vec3{};
        die.topValue = face;
        die.settled = !dropIn;
        die.highlightBoost = 0.0F;
        die.audioCooldown = 0.0F;
    }
    state.isRolling = false;
    state.rollElapsed = 0.0F;
}

void triggerRoll(EngineContext& context, DiceWorldState& state, bool hasImpulse, Vec3 impulse) {
    const std::uint32_t count = std::clamp<std::uint32_t>(state.diceCount, 1U, Dice3DScene::kMaxDice);
    const PlayBounds bounds = computeBounds(state.viewAspect);
    const float h = halfSizeForCount(count, bounds.halfX);
    const float spacing = std::min(h * 2.15F, (bounds.halfX - h * 1.35F) * 0.90F);
    const int cols = (count <= 3U) ? static_cast<int>(count) : 3;
    const int rows = (static_cast<int>(count) + cols - 1) / cols;

    for (std::uint32_t i = 0; i < count; ++i) {
        const int r = static_cast<int>(i) / cols;
        const int c = static_cast<int>(i) % cols;
        const int colsInRow = (r == rows - 1) ? (static_cast<int>(count) - r * cols) : cols;

        auto& die = state.bodies[i];
        die.halfSize = h;

        // Launch from centered formation within safe viewport bounds
        const float baseX = (static_cast<float>(c) - static_cast<float>(colsInRow - 1) * 0.5F) * spacing * 0.82F;
        const float baseZ = (static_cast<float>(r) - static_cast<float>(rows - 1) * 0.5F) * spacing * 0.82F + 0.25F;
        die.position = {
            baseX + nextRandomRange(state, -0.20F, 0.20F),
            h + 1.35F + nextRandomRange(state, 0.2F, 1.15F) + static_cast<float>(i) * 0.14F,
            baseZ + nextRandomRange(state, -0.20F, 0.20F),
        };
        clampDieInsideBounds(die, bounds);

        if (hasImpulse) {
            die.velocity = {
                std::clamp(impulse.x + nextRandomRange(state, -2.2F, 2.2F), -10.5F, 10.5F),
                std::clamp(std::abs(impulse.y) + nextRandomRange(state, 4.5F, 8.0F), 5.0F, 11.5F),
                std::clamp(impulse.z + nextRandomRange(state, -2.2F, 2.2F), -10.5F, 10.5F),
            };
        } else {
            // Energetic natural toss: upward + angled toward center/top so they tumble across the table
            die.velocity = {
                nextRandomRange(state, -5.8F, 5.8F) - die.position.x * 1.1F,
                nextRandomRange(state, 6.2F, 9.8F),
                nextRandomRange(state, -6.5F, 3.2F) - die.position.z * 0.9F,
            };
        }

        // Random initial 3D orientation + brisk spin
        const Vec3 axis{
            nextRandomRange(state, -1.0F, 1.0F),
            nextRandomRange(state, -1.0F, 1.0F),
            nextRandomRange(state, -1.0F, 1.0F),
        };
        die.orientation = Quat::fromAxisAngle(axis, nextRandomRange(state, 0.0F, 6.2831853F));
        die.angularVelocity = {
            nextRandomRange(state, -16.0F, 16.0F),
            nextRandomRange(state, -12.0F, 12.0F),
            nextRandomRange(state, -16.0F, 16.0F),
        };
        if (die.angularVelocity.length() < 8.0F) {
            die.angularVelocity.x += 10.0F;
        }
        die.settled = false;
        die.highlightBoost = 0.0F;
        die.audioCooldown = 0.0F;
    }

    state.isRolling = true;
    state.rollElapsed = 0.0F;
    ++state.hapticSequence;
    state.hapticStrength = 0.28F;
    context.audioEvents().push({520.0F, 0.06F, 0.035F});
}

void publishSnapshot(EngineContext& context, const DiceWorldState& state) {
    StateSnapshot snapshot{};
    snapshot.eventSequence = state.hapticSequence;
    snapshot.eventStrength = state.hapticStrength;
    snapshot.integers[0] = state.rollGeneration;
    snapshot.integers[1] = state.isRolling ? 1U : 0U;
    snapshot.integers[2] = state.diceCount;
    std::uint32_t total = 0U;
    for (std::uint32_t i = 0; i < state.diceCount; ++i) {
        const auto val = static_cast<std::uint32_t>(std::clamp(state.bodies[i].topValue, 1, 6));
        snapshot.integers[4U + i] = val;
        total += val;
    }
    snapshot.integers[3] = total;
    context.snapshots().publish(snapshot);
}

void resolveFloorCollision(EngineContext& context, DiceWorldState& state, DieBody& die) {
    const float h = die.halfSize;
    const float invI = 1.5F / (h * h); // Uniform cube m=1, I = (2/3) * h^2

    Vec3 contactSum{};
    int contactCount = 0;
    float maxPen = 0.0F;

    for (int sx = -1; sx <= 1; sx += 2) {
        for (int sy = -1; sy <= 1; sy += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                const Vec3 localCorner{
                    static_cast<float>(sx) * h,
                    static_cast<float>(sy) * h,
                    static_cast<float>(sz) * h,
                };
                const Vec3 r = die.orientation.rotate(localCorner);
                const float worldY = die.position.y + r.y;
                if (worldY < 0.0F) {
                    const float pen = -worldY;
                    if (pen > maxPen) maxPen = pen;
                    contactSum += r;
                    ++contactCount;
                }
            }
        }
    }

    if (contactCount == 0) return;

    die.position.y += maxPen;
    const Vec3 rAvg = contactSum / static_cast<float>(contactCount);
    const Vec3 vC = die.velocity + die.angularVelocity.cross(rAvg);

    if (vC.y < 0.0F) {
        const Vec3 n{0.0F, 1.0F, 0.0F};
        const Vec3 rCrossN = rAvg.cross(n);
        const float denom = 1.0F + invI * rCrossN.lengthSquared();
        const float impactSpeed = -vC.y;
        const float e = (impactSpeed > 1.35F) ? kRestitutionFloor : 0.0F;
        const float jN = (1.0F + e) * impactSpeed / denom;

        die.velocity.y += jN;
        die.angularVelocity += rCrossN * (jN * invI);

        // Coulomb tangential friction with spin coupling
        const Vec3 vT{vC.x, 0.0F, vC.z};
        const float tSpeed = vT.length();
        if (tSpeed > 1e-4F) {
            const Vec3 tDir = vT / tSpeed;
            const Vec3 rCrossT = rAvg.cross(tDir);
            const float denomT = 1.0F + invI * rCrossT.lengthSquared();
            const float jT = std::min(tSpeed / denomT, kFrictionFloor * jN);
            die.velocity -= tDir * jT;
            die.angularVelocity -= rCrossT * (jT * invI);
        }

        emitClack(context, state, die, impactSpeed, /*isDieToDie=*/false);
    }
}

void resolveWallCollisions(EngineContext& context, DiceWorldState& state, DieBody& die, const PlayBounds& bounds) {
    const float r = die.halfSize * 1.35F;
    const float maxX = std::max(0.15F, bounds.halfX - r);
    const float minZ = bounds.zMin + r;
    const float maxZ = std::max(minZ, bounds.zMax - r);

    if (die.position.x < -maxX) {
        die.position.x = -maxX;
        if (die.velocity.x < 0.0F) {
            const float speed = -die.velocity.x;
            die.velocity.x = speed * kRestitutionWall;
            die.angularVelocity.z -= speed * 1.2F;
            emitClack(context, state, die, speed, false);
        }
    } else if (die.position.x > maxX) {
        die.position.x = maxX;
        if (die.velocity.x > 0.0F) {
            const float speed = die.velocity.x;
            die.velocity.x = -speed * kRestitutionWall;
            die.angularVelocity.z += speed * 1.2F;
            emitClack(context, state, die, speed, false);
        }
    }

    if (die.position.z < minZ) {
        die.position.z = minZ;
        if (die.velocity.z < 0.0F) {
            const float speed = -die.velocity.z;
            die.velocity.z = speed * kRestitutionWall;
            die.angularVelocity.x += speed * 1.2F;
            emitClack(context, state, die, speed, false);
        }
    } else if (die.position.z > maxZ) {
        die.position.z = maxZ;
        if (die.velocity.z > 0.0F) {
            const float speed = die.velocity.z;
            die.velocity.z = -speed * kRestitutionWall;
            die.angularVelocity.x -= speed * 1.2F;
            emitClack(context, state, die, speed, false);
        }
    }
}

void resolveDicePairCollisions(EngineContext& context, DiceWorldState& state, const PlayBounds& bounds) {
    const std::uint32_t count = state.diceCount;
    const bool latePhase = state.rollElapsed > 1.8F;
    for (std::uint32_t i = 0; i < count; ++i) {
        for (std::uint32_t j = i + 1U; j < count; ++j) {
            auto& a = state.bodies[i];
            auto& b = state.bodies[j];
            if (a.settled && b.settled) continue;

            Vec3 delta = b.position - a.position;
            const bool bothLow = (a.position.y <= a.halfSize * 1.65F && b.position.y <= b.halfSize * 1.65F) || latePhase;
            if (bothLow) {
                delta.y = 0.0F;
            }
            const float minDist = (a.halfSize + b.halfSize) * 1.18F;
            const float distSq = delta.lengthSquared();
            if (distSq >= minDist * minDist) continue;

            const float dist = std::sqrt(std::max(distSq, 1e-6F));
            Vec3 normal = (dist > 1e-4F)
                ? (delta / dist)
                : Vec3{((i + j) % 2U == 0U) ? 1.0F : 0.0F, 0.0F, ((i + j) % 2U == 0U) ? 0.0F : 1.0F};
            const float overlap = minDist - dist;

            // Positional separation (never lift dice upward off the floor in XZ mode)
            const float sepFactor = latePhase ? 0.42F : 0.50F;
            const Vec3 push = normal * (overlap * sepFactor);
            if (!a.settled) a.position -= push;
            if (!b.settled) b.position += push;
            clampDieInsideBounds(a, bounds);
            clampDieInsideBounds(b, bounds);

            const Vec3 relVel = b.velocity - a.velocity;
            const float velAlongNormal = relVel.dot(normal);
            if (velAlongNormal < 0.0F) {
                const float impact = -velAlongNormal;
                const float restitution = (impact > 0.45F && !latePhase) ? kRestitutionDice : 0.0F;
                const float impulse = (1.0F + restitution) * impact * 0.5F;
                if (!a.settled) a.velocity -= normal * impulse;
                if (!b.settled) b.velocity += normal * impulse;

                if (impact > 0.35F && !latePhase) {
                    // Impart crisp rotational kick on real impacts only
                    const Vec3 spinAxis = normal.cross(Vec3{0.0F, 1.0F, 0.0F});
                    if (!a.settled) a.angularVelocity += spinAxis * (impact * 1.25F);
                    if (!b.settled) b.angularVelocity -= spinAxis * (impact * 1.25F);
                    emitClack(context, state, a, impact, /*isDieToDie=*/true);
                }

                if (impact > 0.55F && state.rollElapsed < kMaxRollDuration * 0.78F) {
                    a.settled = false;
                    b.settled = false;
                }
            }
        }
    }
}

void snapDieSettled(DieBody& die) {
    Vec3 bestNormal{};
    die.topValue = computeTopFaceValue(die.orientation, bestNormal);
    const Vec3 up{0.0F, 1.0F, 0.0F};
    const Vec3 axis = bestNormal.cross(up);
    const float axisLen = axis.length();
    if (axisLen > 1e-5F) {
        const float angle = std::atan2(axisLen, std::clamp(bestNormal.dot(up), -1.0F, 1.0F));
        die.orientation = (Quat::fromAxisAngle(axis / axisLen, angle) * die.orientation).normalized();
    }
    die.position.y = die.halfSize;
    die.velocity = {};
    die.angularVelocity = {};
    die.settled = true;
    die.highlightBoost = 1.0F;
    die.topValue = computeTopFaceValue(die.orientation, bestNormal);
}

void diceTickSystem(EngineContext& context, float dt) {
    auto* state = worldState(context);
    if (!state) return;

    state->idleTime += dt;
    if (state->hapticCooldown > 0.0F) state->hapticCooldown = std::max(0.0F, state->hapticCooldown - dt);

    const std::uint32_t count = std::clamp<std::uint32_t>(state->diceCount, 1U, Dice3DScene::kMaxDice);
    const PlayBounds bounds = computeBounds(state->viewAspect);

    bool anyActive = false;
    for (std::uint32_t i = 0; i < count; ++i) {
        if (!state->bodies[i].settled) {
            anyActive = true;
            break;
        }
    }
    if (state->isRolling || anyActive) {
        state->rollElapsed += dt;
    }

    for (std::uint32_t i = 0; i < count; ++i) {
        auto& die = state->bodies[i];
        if (die.audioCooldown > 0.0F) die.audioCooldown = std::max(0.0F, die.audioCooldown - dt);
        if (die.highlightBoost > 0.0F) die.highlightBoost = std::max(0.0F, die.highlightBoost - dt * 1.8F);

        if (die.settled) continue;

        // Integrate linear & angular motion
        die.velocity.y += kGravity * dt;
        const float linearDrag = (state->rollElapsed > 1.9F) ? 0.90F : 0.996F;
        const float angularDrag = (state->rollElapsed > 1.9F) ? 0.87F : 0.992F;
        die.velocity *= linearDrag;
        die.angularVelocity *= angularDrag;

        die.position += die.velocity * dt;

        const float omegaLen = die.angularVelocity.length();
        if (omegaLen > 1e-5F) {
            const Quat dq = Quat::fromAxisAngle(die.angularVelocity / omegaLen, omegaLen * dt);
            die.orientation = (dq * die.orientation).normalized();
        }

        resolveFloorCollision(context, *state, die);
        resolveWallCollisions(context, *state, die, bounds);
    }

    resolveDicePairCollisions(context, *state, bounds);

    // Re-clamp after die-to-die separation so colliding dice can never be pushed off-screen
    for (std::uint32_t i = 0; i < count; ++i) {
        clampDieInsideBounds(state->bodies[i], bounds);
    }

    // Upright settle assist & guaranteed hard-timeout completion
    const bool forceSettle = state->rollElapsed >= kMaxRollDuration;
    bool allSettled = true;
    for (std::uint32_t i = 0; i < count; ++i) {
        auto& die = state->bodies[i];
        if (die.settled) continue;

        if (forceSettle) {
            snapDieSettled(die);
            clampDieInsideBounds(die, bounds);
            continue;
        }

        Vec3 bestNormal{};
        die.topValue = computeTopFaceValue(die.orientation, bestNormal);

        const float linSpeed = die.velocity.length();
        const float angSpeed = die.angularVelocity.length();
        const bool nearFloor = die.position.y <= die.halfSize * 1.38F;
        const bool slowEnough = (linSpeed < 0.95F && angSpeed < 3.0F) || state->rollElapsed > 2.1F;

        if (nearFloor && slowEnough) {
            // Smoothly pull nearest face upright so the die never balances awkwardly on an edge
            const Vec3 up{0.0F, 1.0F, 0.0F};
            const Vec3 axis = bestNormal.cross(up);
            const float axisLen = axis.length();
            if (axisLen > 1e-4F) {
                const float angle = std::atan2(axisLen, std::clamp(bestNormal.dot(up), -1.0F, 1.0F));
                const Quat fix = Quat::fromAxisAngle(axis / axisLen, angle * std::min(1.0F, dt * 15.0F));
                die.orientation = (fix * die.orientation).normalized();
            }
            die.velocity *= 0.85F;
            die.angularVelocity *= 0.82F;
            die.position.y = die.halfSize + (die.position.y - die.halfSize) * 0.80F;

            if (linSpeed < 0.14F && angSpeed < 0.32F && bestNormal.y > 0.990F) {
                snapDieSettled(die);
            }
        }

        if (!die.settled) allSettled = false;
    }

    if (state->isRolling && allSettled) {
        state->isRolling = false;
        ++state->rollGeneration;
        ++state->hapticSequence;
        state->hapticStrength = 0.22F;
        publishSnapshot(context, *state);
    } else if (!state->hasPublishedInitial) {
        state->hasPublishedInitial = true;
        publishSnapshot(context, *state);
    } else if (state->isRolling) {
        publishSnapshot(context, *state);
    }
}

void diceRenderSystem(EngineContext& context, float) {
    auto* state = worldState(context);
    if (!state) return;

    auto& cameras = context.registry().pool<Camera2D>();
    if (!cameras.empty()) {
        auto& cam = cameras.front();
        cam.clearColor = state->palette.tableColor;
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;
        cam.additiveBlending = false;
    }

    auto& scenes = context.registry().pool<Dice3DScene>();
    if (scenes.empty()) return;
    auto& scene = scenes.front();

    const PlayBounds bounds = computeBounds(state->viewAspect);
    scene.cameraPos = bounds.cameraPos;
    scene.cameraTarget = bounds.cameraTarget;
    scene.fovDegrees = kFovDegrees;
    scene.tableColor = state->palette.tableColor;
    scene.accentColor = state->palette.accentColor;
    scene.isDarkTheme = state->palette.isDarkTheme;
    scene.diceCount = std::clamp<std::uint32_t>(state->diceCount, 1U, Dice3DScene::kMaxDice);

    for (std::uint32_t i = 0; i < scene.diceCount; ++i) {
        const auto& body = state->bodies[i];
        auto& inst = scene.dice[i];
        inst.position = body.position;
        inst.orientation = body.orientation;
        inst.scale = body.halfSize * 2.0F;
        inst.bodyColor = state->palette.bodyColor;
        inst.pipColor = state->palette.pipColor;
        inst.redPipColor = state->palette.redPipColor;
        inst.highlightBoost = body.highlightBoost;
    }
}

struct DiceRegistrar {
    DiceRegistrar() {
        GameRegistry::registerGame("dice", [] { return std::make_unique<DiceGame>(); });
    }
};

const DiceRegistrar registrar;

}  // namespace

void DiceGame::onAttach(EngineContext& context) {
    context.gravity = {};
    context.systems().addPrePhysics(diceTickSystem);
    context.systems().addPostPhysics(diceRenderSystem);
}

void DiceGame::onStart(EngineContext& context) {
    auto& registry = context.registry();
    registry.clear();
    context.events().clear();

    const Entity root = registry.create();
    auto& state = registry.add<DiceWorldState>(root);
    std::random_device rd;
    state.randomState = rd() | 1U;
    state.diceCount = 1U;

    auto& cam = registry.add<Camera2D>(root);
    cam.bloomStrength = 0.0F;
    cam.toneMappingExposure = 0.0F;
    cam.additiveBlending = false;

    registry.add<Dice3DScene>(root);
    arrangeDiceIdle(state, /*dropIn=*/true);
    publishSnapshot(context, state);
}

void DiceGame::onCommand(EngineContext& context, const Command& command) {
    auto* state = worldState(context);
    if (!state) return;

    if (command.type == kDiceCmdSetCount) {
        const std::uint32_t nextCount = std::clamp<std::uint32_t>(readU32(command, 0), 1U, Dice3DScene::kMaxDice);
        if (nextCount != state->diceCount) {
            state->diceCount = nextCount;
            arrangeDiceIdle(*state, /*dropIn=*/true);
            publishSnapshot(context, *state);
        }
        return;
    }

    if (command.type == kDiceCmdRoll) {
        if (command.payloadSize >= 12U) {
            const Vec3 impulse{
                readFloat(command, 0),
                readFloat(command, 4),
                readFloat(command, 8),
            };
            triggerRoll(context, *state, /*hasImpulse=*/true, impulse);
        } else {
            triggerRoll(context, *state, /*hasImpulse=*/false, {});
        }
        publishSnapshot(context, *state);
        return;
    }

    if (command.type == kDiceCmdTheme) {
        if (command.payloadSize >= 24U) {
            state->palette.tableColor = readArgbColor(command, 0);
            state->palette.accentColor = readArgbColor(command, 4);
            state->palette.bodyColor = readArgbColor(command, 8);
            state->palette.pipColor = readArgbColor(command, 12);
            state->palette.redPipColor = readArgbColor(command, 16);
            state->palette.isDarkTheme = readFloat(command, 20);
        }
        return;
    }

    if (command.type == kDiceCmdViewport) {
        const float aspect = readFloat(command, 0);
        if (aspect > 0.2F && aspect < 4.0F) {
            state->viewAspect = aspect;
            const PlayBounds bounds = computeBounds(aspect);
            const float h = halfSizeForCount(state->diceCount, bounds.halfX);
            for (std::uint32_t i = 0; i < state->diceCount; ++i) {
                state->bodies[i].halfSize = h;
                clampDieInsideBounds(state->bodies[i], bounds);
            }
        }
        return;
    }

    const auto common = static_cast<CommonCommand>(command.type);
    if (common == CommonCommand::PointerDown) {
        state->pointerActive = true;
        state->pointerDownX = readFloat(command, 0);
        state->pointerDownY = readFloat(command, 4);
        state->pointerLastX = state->pointerDownX;
        state->pointerLastY = state->pointerDownY;
        state->pointerStartTime = state->idleTime;
        return;
    }
    if (common == CommonCommand::PointerMove && state->pointerActive) {
        state->pointerLastX = readFloat(command, 0);
        state->pointerLastY = readFloat(command, 4);
        return;
    }
    if (common == CommonCommand::PointerUp && state->pointerActive) {
        state->pointerActive = false;
        const float dx = state->pointerLastX - state->pointerDownX;
        const float dy = state->pointerLastY - state->pointerDownY;
        const float dist = std::sqrt(dx * dx + dy * dy);
        const float elapsed = std::max(0.05F, state->idleTime - state->pointerStartTime);

        if (dist > 0.04F) {
            // Convert screen swipe into 3D throw impulse
            const float speedScale = std::clamp(dist / elapsed, 0.6F, 2.8F) * 4.8F;
            const Vec3 impulse{
                (dx / dist) * speedScale,
                5.5F + std::min(4.5F, dist * 8.0F),
                (dy / dist) * speedScale,
            };
            triggerRoll(context, *state, /*hasImpulse=*/true, impulse);
            publishSnapshot(context, *state);
        } else if (elapsed < 0.35F) {
            // Quick tap on tabletop triggers a roll
            triggerRoll(context, *state, /*hasImpulse=*/false, {});
            publishSnapshot(context, *state);
        }
        return;
    }
    if (common == CommonCommand::Reset) {
        triggerRoll(context, *state, /*hasImpulse=*/false, {});
        publishSnapshot(context, *state);
    }
}

void DiceGame::onDetach(EngineContext& context) {
    context.registry().clear();
    context.events().clear();
}

}  // namespace onebox::dice
