#include "onebox/physics/PhysicsSystem.hpp"

#include <algorithm>
#include <cmath>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox {
namespace {

struct Contact {
    Vec2 normal{};
    Vec2 point{};
    float penetration = 0.0F;
    bool hit = false;
};

struct Candidate {
    Entity entity = kInvalidEntity;
    float restitution = 0.9F;
    float friction = 0.0F;
    bool isCircle = false;
    bool resolved = false;
};

Vec2 rotate(const Vec2& value, float angle) {
    const float cosine = std::cos(angle);
    const float sine = std::sin(angle);
    return {value.x * cosine - value.y * sine, value.x * sine + value.y * cosine};
}

Contact circleCircle(
    const Transform& aTransform,
    const CircleCollider& aCollider,
    const Transform& bTransform,
    const CircleCollider& bCollider
) {
    const Vec2 delta = aTransform.position - bTransform.position;
    const float radius = aCollider.radius + bCollider.radius;
    const float distanceSquared = dot(delta, delta);
    if (distanceSquared >= radius * radius) return {};
    const float distance = std::sqrt(std::max(distanceSquared, 0.000001F));
    const Vec2 normal = distanceSquared > 0.000001F ? delta / distance : Vec2{0.0F, -1.0F};
    return {normal, aTransform.position - normal * aCollider.radius, radius - distance, true};
}

Contact circleBox(
    const Transform& circleTransform,
    const CircleCollider& circle,
    const Transform& boxTransform,
    const BoxCollider& box
) {
    const bool rotated = std::abs(boxTransform.rotation) > 0.0001F;
    const Vec2 diff = circleTransform.position - boxTransform.position;
    const Vec2 local = rotated ? rotate(diff, -boxTransform.rotation) : diff;
    const Vec2 closest{
        std::clamp(local.x, -box.halfSize.x, box.halfSize.x),
        std::clamp(local.y, -box.halfSize.y, box.halfSize.y),
    };
    const Vec2 delta = local - closest;
    const float distanceSquared = dot(delta, delta);
    Vec2 normalLocal{};
    float penetration = 0.0F;
    if (distanceSquared > 0.000001F) {
        if (distanceSquared >= circle.radius * circle.radius) return {};
        const float distance = std::sqrt(distanceSquared);
        normalLocal = delta / distance;
        penetration = circle.radius - distance;
    } else {
        const float xGap = box.halfSize.x - std::abs(local.x);
        const float yGap = box.halfSize.y - std::abs(local.y);
        if (xGap < yGap) {
            normalLocal = {local.x >= 0.0F ? 1.0F : -1.0F, 0.0F};
            penetration = circle.radius + xGap;
        } else {
            normalLocal = {0.0F, local.y >= 0.0F ? 1.0F : -1.0F};
            penetration = circle.radius + yGap;
        }
    }
    const Vec2 normal = rotated ? rotate(normalLocal, boxTransform.rotation) : normalLocal;
    return {normal, circleTransform.position - normal * circle.radius, penetration, true};
}

bool layersMatch(std::uint16_t aLayer, std::uint16_t aMask, std::uint16_t bLayer, std::uint16_t bMask) {
    return (aMask & bLayer) != 0U && (bMask & aLayer) != 0U;
}

void resolveContact(
    EngineContext& context,
    Entity a,
    Entity b,
    const Contact& contact,
    float restitution,
    float friction,
    bool sensor
) {
    if (!contact.hit) return;
    auto& registry = context.registry();
    auto* velocity = registry.get<Velocity>(a);
    const auto* otherVelocity = registry.get<Velocity>(b);
    const Vec2 bVelocity = otherVelocity ? otherVelocity->value : Vec2{};
    const float approach = velocity ? dot(velocity->value - bVelocity, contact.normal) : 0.0F;
    const float impulse = std::max(0.0F, -approach);
    if (!sensor) {
        registry.get<Transform>(a)->position += contact.normal * (contact.penetration + 0.001F);
        if (velocity && approach < 0.0F) {
            velocity->value -= contact.normal * ((1.0F + restitution) * approach);
            const Vec2 normalVelocity = contact.normal * dot(velocity->value, contact.normal);
            const Vec2 tangentVelocity = velocity->value - normalVelocity;
            velocity->value -= tangentVelocity * std::clamp(friction, 0.0F, 1.0F);
        }
    }
    context.events().publish({a, b, impulse, contact.normal, contact.point});
}

}  // namespace

void spatialGridSystem(EngineContext& context, float) {
    context.grid().update(context.registry());
}

void physicsSystem(EngineContext& context, float deltaSeconds) {
    auto& registry = context.registry();
    auto& bodies = registry.pool<RigidBody>();
    const auto& transforms = registry.pool<Transform>();
    const auto& circles = registry.pool<CircleCollider>();
    const auto& boxes = registry.pool<BoxCollider>();
    static thread_local std::vector<Entity> dynamicEntities;
    static thread_local std::vector<Candidate> candidates;

    dynamicEntities.clear();
    for (const Entity entity : bodies.entities()) {
        if (const RigidBody* body = bodies.get(entity); body && body->dynamic) {
            dynamicEntities.push_back(entity);
        }
    }

    for (const Entity entity : dynamicEntities) {
        auto* body = bodies.get(entity);
        auto* transform = registry.get<Transform>(entity);
        auto* velocity = registry.get<Velocity>(entity);
        const auto* circle = circles.get(entity);
        if (!body || !body->dynamic || !transform || !velocity || !circle) continue;

        velocity->value += context.gravity * (body->gravityScale * deltaSeconds);
        const float travel = length(velocity->value) * deltaSeconds;
        const float maxStep = std::max(4.5F, circle->radius * 0.72F);
        const int subSteps = std::clamp(static_cast<int>(std::ceil(travel / maxStep)), 1, 4);
        const float stepDt = deltaSeconds / static_cast<float>(subSteps);

        for (int step = 0; step < subSteps; ++step) {
            transform->position += velocity->value * stepDt;
            const Vec2 radius{circle->radius, circle->radius};
            candidates.clear();
            const bool checkSensors = (step == subSteps - 1);

            context.grid().forEachNearby(
                transform->position - radius,
                transform->position + radius,
                [&](Entity other) {
                    if (other == entity) return;
                    const RigidBody* otherBody = bodies.get(other);
                    const Transform* otherTransform = transforms.get(other);
                    if (!otherBody || otherBody->dynamic || !otherTransform) return;

                    if (const CircleCollider* otherCircle = circles.get(other)) {
                        if (!layersMatch(circle->layer, circle->mask, otherCircle->layer, otherCircle->mask)) return;
                        const bool isSensor = circle->sensor || otherCircle->sensor;
                        if (isSensor) {
                            if (!checkSensors) return;
                            const Contact contact = circleCircle(*transform, *circle, *otherTransform, *otherCircle);
                            resolveContact(
                                context,
                                entity,
                                other,
                                contact,
                                std::max(circle->restitution, otherCircle->restitution),
                                std::max(circle->friction, otherCircle->friction),
                                true
                            );
                            return;
                        }
                        candidates.push_back({
                            other,
                            std::max(circle->restitution, otherCircle->restitution),
                            std::max(circle->friction, otherCircle->friction),
                            true,
                            false,
                        });
                        return;
                    }
                    if (const BoxCollider* box = boxes.get(other)) {
                        if (!layersMatch(circle->layer, circle->mask, box->layer, box->mask)) return;
                        const bool isPiercing = (circle->pierceMask & box->layer) != 0U;
                        const bool isSensor = circle->sensor || box->sensor || isPiercing;
                        if (isSensor) {
                            if (!checkSensors && !isPiercing) return;
                            const Contact contact = circleBox(*transform, *circle, *otherTransform, *box);
                            resolveContact(
                                context,
                                entity,
                                other,
                                contact,
                                std::max(circle->restitution, box->restitution),
                                std::max(circle->friction, box->friction),
                                true
                            );
                            return;
                        }
                        candidates.push_back({
                            other,
                            std::max(circle->restitution, box->restitution),
                            std::max(circle->friction, box->friction),
                            false,
                            false,
                        });
                    }
                }
            );

            for (int iteration = 0; iteration < 4 && !candidates.empty(); ++iteration) {
                int bestIndex = -1;
                Contact bestContact{};
                for (std::size_t i = 0; i < candidates.size(); ++i) {
                    const Candidate& candidate = candidates[i];
                    if (candidate.resolved) continue;
                    const Transform* otherTransform = transforms.get(candidate.entity);
                    if (!otherTransform) continue;
                    Contact contact{};
                    if (candidate.isCircle) {
                        if (const CircleCollider* otherCircle = circles.get(candidate.entity)) {
                            contact = circleCircle(*transform, *circle, *otherTransform, *otherCircle);
                        }
                    } else {
                        if (const BoxCollider* box = boxes.get(candidate.entity)) {
                            contact = circleBox(*transform, *circle, *otherTransform, *box);
                        }
                    }
                    if (contact.hit && contact.penetration > bestContact.penetration) {
                        bestContact = contact;
                        bestIndex = static_cast<int>(i);
                    }
                }
                if (bestIndex < 0) break;
                Candidate& winner = candidates[static_cast<std::size_t>(bestIndex)];
                winner.resolved = true;
                resolveContact(
                    context,
                    entity,
                    winner.entity,
                    bestContact,
                    winner.restitution,
                    winner.friction,
                    false
                );
            }
        }
    }
}

}  // namespace onebox
