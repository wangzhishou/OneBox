#include "onebox/physics/UniformGrid.hpp"

#include <algorithm>
#include <cmath>

#include "onebox/core/Components.hpp"

namespace onebox {

void UniformGrid::configure(Vec2 worldSize, float cellSize) {
    worldSize_ = worldSize;
    cellSize_ = std::max(16.0F, cellSize);
    invCellSize_ = 1.0F / cellSize_;
    cols_ = static_cast<int>(std::ceil(worldSize_.x * invCellSize_)) + 2;
    rows_ = static_cast<int>(std::ceil(worldSize_.y * invCellSize_)) + 2;
    cells_.resize(static_cast<std::size_t>(cols_ * rows_));
    dirty_ = true;
}

void UniformGrid::update(const Registry& registry) {
    if (incrementalStatic_ && !dirty_) return;
    rebuild(registry);
    dirty_ = false;
}

void UniformGrid::removeEntity(Entity entity) {
    if (entity == alwaysVisit_) {
        alwaysVisit_ = kInvalidEntity;
        return;
    }
    if (!incrementalStatic_ || entity >= entitySpans_.size()) return;
    CellSpan& span = entitySpans_[entity];
    if (!span.valid) return;
    for (int y = span.minY; y <= span.maxY; ++y) {
        const int rowOffset = y * cols_;
        for (int x = span.minX; x <= span.maxX; ++x) {
            auto& bucket = cells_[static_cast<std::size_t>(rowOffset + x)];
            for (std::size_t i = 0; i < bucket.size(); ++i) {
                if (bucket[i] == entity) {
                    bucket[i] = bucket.back();
                    bucket.pop_back();
                    break;
                }
            }
        }
    }
    span.valid = false;
}

void UniformGrid::rebuild(const Registry& registry) {
    if (cols_ <= 0 || rows_ <= 0) configure(worldSize_, cellSize_);
    for (auto& cell : cells_) cell.clear();
    if (incrementalStatic_) {
        for (auto& span : entitySpans_) span.valid = false;
    }

    const auto& bodies = registry.pool<RigidBody>();
    const auto& transforms = registry.pool<Transform>();
    const auto& circles = registry.pool<CircleCollider>();
    const auto& boxes = registry.pool<BoxCollider>();

    for (const Entity entity : bodies.entities()) {
        if (incrementalStatic_ && entity == alwaysVisit_) continue;
        const RigidBody* body = bodies.get(entity);
        if (!body || body->dynamic) continue;
        const Transform* transform = transforms.get(entity);
        if (!transform) continue;

        Vec2 minimum{};
        Vec2 maximum{};
        if (const CircleCollider* circle = circles.get(entity)) {
            minimum = transform->position - Vec2{circle->radius, circle->radius};
            maximum = transform->position + Vec2{circle->radius, circle->radius};
        } else if (const BoxCollider* box = boxes.get(entity)) {
            Vec2 extent = box->halfSize;
            if (std::abs(transform->rotation) > 0.0001F) {
                const float cosine = std::abs(std::cos(transform->rotation));
                const float sine = std::abs(std::sin(transform->rotation));
                extent = {
                    box->halfSize.x * cosine + box->halfSize.y * sine,
                    box->halfSize.x * sine + box->halfSize.y * cosine,
                };
            }
            minimum = transform->position - extent;
            maximum = transform->position + extent;
        } else {
            continue;
        }

        const int minX = clampCol(static_cast<int>(std::floor(minimum.x * invCellSize_)) + 1);
        const int minY = clampRow(static_cast<int>(std::floor(minimum.y * invCellSize_)) + 1);
        const int maxX = clampCol(static_cast<int>(std::floor(maximum.x * invCellSize_)) + 1);
        const int maxY = clampRow(static_cast<int>(std::floor(maximum.y * invCellSize_)) + 1);
        if (incrementalStatic_) {
            if (entitySpans_.size() <= entity) entitySpans_.resize(entity + 64U);
            entitySpans_[entity] = CellSpan{minX, minY, maxX, maxY, true};
        }
        for (int y = minY; y <= maxY; ++y) {
            const int rowOffset = y * cols_;
            for (int x = minX; x <= maxX; ++x) {
                cells_[static_cast<std::size_t>(rowOffset + x)].push_back(entity);
            }
        }
    }
}

}  // namespace onebox
