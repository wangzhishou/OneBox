#pragma once

#include <array>
#include <cstdint>

#include "onebox/math/Math3D.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox {

struct Transform {
    Vec2 position{};
    float rotation = 0.0F;
};

struct Velocity {
    Vec2 value{};
};

struct RigidBody {
    bool dynamic = false;
    float gravityScale = 1.0F;
};

struct CircleCollider {
    float radius = 1.0F;
    float restitution = 0.9F;
    float friction = 0.0F;
    std::uint16_t layer = 1;
    std::uint16_t mask = 0xFFFFU;
    bool sensor = false;
};

struct BoxCollider {
    Vec2 halfSize{1.0F, 1.0F};
    float restitution = 0.9F;
    float friction = 0.0F;
    std::uint16_t layer = 1;
    std::uint16_t mask = 0xFFFFU;
    bool sensor = false;
};

enum class SdfShape : std::uint32_t {
    Circle = 0,
    RoundedBox = 1,
    SplitBrick = 2,
    ArmorBrick = 3,
    BombBrick = 4,
    EnlargeBrick = 5,
};

struct GlowRender {
    SdfShape shape = SdfShape::Circle;
    Vec2 size{1.0F, 1.0F};
    std::array<float, 4> color{1.0F, 1.0F, 1.0F, 1.0F};
    std::array<float, 4> accentColor{0.0F, 0.0F, 0.0F, 0.0F};
    float emissive = 0.0F;
    float sphericalShading = 0.0F;
};

struct Particle {
    float remaining = 0.0F;
    float lifetime = 0.0F;
};

struct Camera2D {
    Vec2 offset{};
    float trauma = 0.0F;
    std::array<float, 4> clearColor{0.004F, 0.007F, 0.025F, 1.0F};
    float toneMappingExposure = 1.12F;
    float bloomStrength = 1.0F;
    bool additiveBlending = true;
    bool alignWorldToTop = false;
    bool fillViewport = false;
};

struct Dice3DInstance {
    Vec3 position{0.0F, 0.55F, 0.0F};
    Quat orientation{};
    float scale = 1.1F;
    std::array<float, 4> bodyColor{0.97F, 0.96F, 0.93F, 1.0F};
    std::array<float, 4> pipColor{0.13F, 0.15F, 0.20F, 1.0F};
    std::array<float, 4> redPipColor{0.84F, 0.20F, 0.22F, 1.0F};
    float highlightBoost = 0.0F;
};

struct Dice3DScene {
    static constexpr std::size_t kMaxDice = 6;
    Vec3 cameraPos{0.0F, 11.2F, 4.8F};
    Vec3 cameraTarget{0.0F, 0.0F, 0.35F};
    float fovDegrees = 38.0F;
    std::array<float, 4> tableColor{0.95F, 0.95F, 0.97F, 1.0F};
    std::array<float, 4> accentColor{0.35F, 0.48F, 0.85F, 1.0F};
    float isDarkTheme = 0.0F;
    std::uint32_t diceCount = 0;
    std::array<Dice3DInstance, kMaxDice> dice{};
};

}  // namespace onebox
