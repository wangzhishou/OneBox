#include <algorithm>
#include <array>
#include <cmath>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::chemistry {
namespace {

// Little endian payload from AtomPreview. Mode 0 = shell diagram, 1..3 = phase models.
struct Model {
    int mode;
    int shellCount;
    int shells[7];
    std::array<float, 3> ink;
    std::array<float, 3> accent;
    int kelvin;
};
static_assert(sizeof(Model) == 64);

constexpr int beadCount = 36;
struct Bead {
    Vec2 position;
    Vec2 velocity;
};

struct Scene {
    std::array<Bead, beadCount> beads{};
    int lastMode = 0;
    Model model{};
    float time = 0;
    float remaining = 0;
    bool paused = false;
};

constexpr float tau = 6.2831853f;

// The transparent texture is square. fillViewport normalizes positions separately
// along the engine's 720 x 1280 axes, while diameters use the shorter pixel scale.
class Sprites {
public:
    explicit Sprites(Registry& registry)
        : registry_(registry), transforms_(registry.pool<Transform>()), dots_(registry.pool<GlowRender>()) {}

    void dot(float x, float y, float diameter, const std::array<float, 3>& color, float opacity = 1) {
        if (used_ == dots_.values().size()) {
            auto entity = registry_.create();
            transforms_.add(entity);
            dots_.add(entity);
        }
        transforms_.values()[used_].position = {360 + x * 720, 640 + y * 1280};
        auto& dot = dots_.values()[used_++];
        dot.size = {diameter * 1280, diameter * 1280};
        dot.color = {color[0], color[1], color[2], opacity};
        dot.emissive = 0.16f;
        dot.sphericalShading = 1;
    }

    void trim() {
        while (dots_.entities().size() > used_) registry_.destroy(dots_.entities().back());
    }

private:
    Registry& registry_;
    ComponentPool<Transform>& transforms_;
    ComponentPool<GlowRender>& dots_;
    size_t used_ = 0;
};

void shells(Sprites& sprites, const Model& m, float time) {
    // Schematic nucleus and neutral electron shells, not quantum trajectories.
    sprites.dot(0, 0, 0.174f, m.accent, 0.18f);
    sprites.dot(0, 0, 0.117f, m.accent);
    for (int layer = 0; layer < m.shellCount; ++layer) {
        const float radius = 0.09f + 0.36f * (layer + 1) / m.shellCount;
        const float speed = (layer % 2 ? -1.f : 1.f) * 1.5f / (1 + 0.45f * layer);
        const float size = std::min(0.054f, radius * 4.1f / std::max(1, m.shells[layer]));
        for (int i = 0; i < m.shells[layer]; ++i) {
            const float theta = speed * time + layer * 1.7f + tau * i / m.shells[layer];
            sprites.dot(radius * std::cos(theta), radius * std::sin(theta), size * 1.65f, m.ink, 0.12f);
            for (int j = 3; j >= 0; --j) {
                const float angle = theta - j * speed * 0.043f;
                sprites.dot(radius * std::cos(angle), radius * std::sin(angle),
                            size * (1 - j * 0.17f), m.ink, j == 0 ? 1.f : 0.45f / j);
            }
        }
    }
}

Vec2 lattice(int i) {
    return {(i % 6 - 2.5f) * 0.14f, (i / 6 - 2.5f) * 0.14f};
}

void reflect(float& position, float& speed, float limit) {
    if (std::abs(position) <= limit) return;
    position = std::copysign(limit, position);
    speed = -std::copysign(std::abs(speed), position);
}

// Equal masses. Correct overlap before exchanging the approaching normal velocities.
void collide(Bead& a, Bead& b, float diameter) {
    const Vec2 delta = b.position - a.position;
    const float distanceSquared = dot(delta, delta);
    if (distanceSquared >= diameter * diameter) return;
    const float distance = std::sqrt(distanceSquared);
    const Vec2 normal = distance > 1e-6f ? delta / distance : Vec2{1, 0};
    const Vec2 shift = normal * ((diameter - distance) * 0.5f);
    a.position -= shift;
    b.position += shift;
    const Vec2 impulse = normal * std::max(0.f, dot(a.velocity - b.velocity, normal));
    a.velocity -= impulse;
    b.velocity += impulse;
}

void matter(Sprites& sprites, Scene& scene, float dt) {
    const auto& m = scene.model;
    const float heat = std::sqrt(m.kelvin / 6200.f);
    const float diameter = m.mode == 3 ? 0.066f : 0.108f;
    const float limit = (0.96f - diameter) / 2;
    for (int i = 0; i < beadCount; ++i) {
        auto& bead = scene.beads[i];
        const float angle = i * 2.4f + scene.time * 3;
        if (scene.lastMode == 0) bead = {lattice(i), {}};
        if (m.mode == 1) {
            // Damped return to the lattice when the material freezes.
            const float amplitude = 0.004f + 0.009f * heat;
            const Vec2 jitter{std::sin(7 * angle), std::cos(8 * angle)};
            bead.position += (lattice(i) + jitter * amplitude - bead.position) * (dt * 34);
            bead.velocity = {};
        } else if (m.mode == 2) {
            const Vec2 agitation{std::sin(angle), std::cos(angle * 1.6f)};
            bead.velocity += (agitation * (1.2f + 2 * heat) + Vec2{0, 2.2f} - bead.velocity * 3) * dt;
            bead.position += bead.velocity * dt;
        } else {
            const float speed = 0.26f + 0.52f * heat;
            if (scene.lastMode != 3) bead.velocity = Vec2{std::cos(angle), std::sin(angle)} * speed;
            bead.velocity += (normalized(bead.velocity) * speed - bead.velocity) * (dt * 2);
            bead.position += bead.velocity * dt;
        }
    }
    scene.lastMode = m.mode;
    for (int pass = 0; pass < 3; ++pass) {
        for (int i = 0; i < beadCount; ++i) {
            auto& bead = scene.beads[i];
            for (int j = 0; j < i; ++j) collide(bead, scene.beads[j], diameter);
            reflect(bead.position.x, bead.velocity.x, limit);
            reflect(bead.position.y, bead.velocity.y, limit);
        }
    }
    for (const auto& bead : scene.beads) {
        sprites.dot(bead.position.x, bead.position.y, diameter, m.ink);
    }
}

void animate(EngineContext& context, float dt) {
    auto& scene = context.registry().pool<Scene>().front();
    context.idle = scene.paused || scene.remaining <= 0;
    if (context.idle) return;
    scene.time += dt;
    scene.remaining -= dt;
    Sprites sprites(context.registry());
    if (scene.model.mode == 0) {
        scene.lastMode = 0;
        shells(sprites, scene.model, scene.time);
    } else {
        matter(sprites, scene, dt);
    }
    sprites.trim();
}

class AtomScene final : public IGame {
    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.systems().addPostPhysics(animate);
    }

    void onStart(EngineContext& context) override {
        auto& registry = context.registry();
        auto entity = registry.create();
        registry.add<Scene>(entity);
        auto& camera = registry.add<Camera2D>(entity);
        camera.clearColor = {};
        camera.fillViewport = true;
        camera.additiveBlending = false;
        camera.toneMappingExposure = 0;
        camera.bloomStrength = 0;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& scene = context.registry().pool<Scene>().front();
        switch (static_cast<CommonCommand>(command.type)) {
            case CommonCommand::Pause: scene.paused = true; break;
            case CommonCommand::Resume: scene.paused = false; break;
            case CommonCommand::GameSpecific: {
                if (command.payloadSize != sizeof(Model)) return;
                Model model{};
                std::memcpy(&model, command.payload.data(), sizeof(model));
                if (model.mode < 0 || model.mode > 3 || model.shellCount < 1 || model.shellCount > 7) return;
                for (int count : model.shells) if (count < 0 || count > 32) return;
                if (model.kelvin < 1 || model.kelvin > 6200) return;
                scene.model = model;
                scene.remaining = 10;
                break;
            }
            default: break;
        }
    }
    void onDetach(EngineContext&) override {}
};

const bool registered = GameRegistry::registerGame("periodic-table", [] {
    return std::make_unique<AtomScene>();
});

}  // namespace
}  // namespace onebox::chemistry
