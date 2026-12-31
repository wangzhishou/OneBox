#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

#include "onebox/ecs/Registry.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox {

class UniformGrid {
public:
    void configure(Vec2 worldSize, float cellSize);
    void rebuild(const Registry& registry);
    void update(const Registry& registry);

    void setIncrementalStatic(bool enabled) {
        incrementalStatic_ = enabled;
        dirty_ = true;
    }
    void setAlwaysVisit(Entity entity) { alwaysVisit_ = entity; }
    void markDirty() { dirty_ = true; }
    void removeEntity(Entity entity);

    template<typename Callback>
    void forEachNearby(Vec2 minimum, Vec2 maximum, Callback&& callback) const {
        if (cellSize_ <= 0.0F || cols_ <= 0 || rows_ <= 0) return;
        const int minX = clampCol(static_cast<int>(std::floor(minimum.x * invCellSize_)) + 1);
        const int minY = clampRow(static_cast<int>(std::floor(minimum.y * invCellSize_)) + 1);
        const int maxX = clampCol(static_cast<int>(std::floor(maximum.x * invCellSize_)) + 1);
        const int maxY = clampRow(static_cast<int>(std::floor(maximum.y * invCellSize_)) + 1);
        ++queryStamp_;
        if (queryStamp_ == 0) {
            std::fill(seen_.begin(), seen_.end(), 0U);
            queryStamp_ = 1;
        }
        if (alwaysVisit_ != kInvalidEntity) {
            if (seen_.size() <= alwaysVisit_) seen_.resize(alwaysVisit_ + 64U, 0U);
            seen_[alwaysVisit_] = queryStamp_;
            callback(alwaysVisit_);
        }
        for (int y = minY; y <= maxY; ++y) {
            const int rowOffset = y * cols_;
            for (int x = minX; x <= maxX; ++x) {
                const auto& bucket = cells_[static_cast<std::size_t>(rowOffset + x)];
                for (const Entity entity : bucket) {
                    if (seen_.size() <= entity) seen_.resize(entity + 64U, 0U);
                    if (seen_[entity] == queryStamp_) continue;
                    seen_[entity] = queryStamp_;
                    callback(entity);
                }
            }
        }
    }

private:
    struct CellSpan {
        int minX = 0;
        int minY = 0;
        int maxX = -1;
        int maxY = -1;
        bool valid = false;
    };

    int clampCol(int col) const { return std::clamp(col, 0, cols_ - 1); }
    int clampRow(int row) const { return std::clamp(row, 0, rows_ - 1); }

    Vec2 worldSize_{720.0F, 1280.0F};
    float cellSize_ = 64.0F;
    float invCellSize_ = 1.0F / 64.0F;
    int cols_ = 0;
    int rows_ = 0;
    bool incrementalStatic_ = false;
    bool dirty_ = true;
    Entity alwaysVisit_ = kInvalidEntity;
    std::vector<std::vector<Entity>> cells_;
    std::vector<CellSpan> entitySpans_;
    mutable std::vector<std::uint32_t> seen_;
    mutable std::uint32_t queryStamp_ = 0;
};

}  // namespace onebox
