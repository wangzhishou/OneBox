#pragma once

#include <algorithm>

namespace onebox {

// The texture and the input viewport can have different pixel densities.
struct PinballProjection {
    float originPxX;
    float originPxY;
    float pxPerUnit;

    // Compensate vertical foreshortening without moving the near edge of the table.
    static constexpr float verticalScale(float perspective) {
        return 1.0F + perspective * 0.235F;
    }

    static PinballProjection fit(float width, float height, float worldWidth,
                                 float minY, float maxY, bool fullBleed,
                                 float safeTop, float safeBottom) {
        const float pad = fullBleed ? 0.0F : std::min(width * 0.022F, 24.0F);
        const float available = std::max(1.0F, height * (1.0F - safeTop - safeBottom));
        const float span = std::max(1.0F, maxY - minY);
        const float scale = std::min((width - pad * 2.0F) / worldWidth, available / span);
        return {
            (width - worldWidth * scale) * 0.5F,
            height * safeTop + (available - span * scale) * 0.5F - minY * scale,
            scale,
        };
    }
};

}  // namespace onebox
