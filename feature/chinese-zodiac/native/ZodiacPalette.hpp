#pragma once

#include <algorithm>
#include <array>

namespace onebox::chinese_zodiac {

using Rgb = std::array<float, 3>;

struct ZodiacThemePalette {
    Rgb primary{0.44F, 0.68F, 1.00F};
    Rgb onPrimary{0.05F, 0.12F, 0.25F};
    Rgb primaryContainer{0.18F, 0.30F, 0.54F};
    Rgb secondary{0.64F, 0.56F, 0.96F};
    Rgb secondaryContainer{0.26F, 0.22F, 0.44F};
    Rgb tertiary{0.96F, 0.64F, 0.48F};
    Rgb tertiaryContainer{0.46F, 0.24F, 0.18F};
    Rgb surfaceContainer{0.15F, 0.17F, 0.24F};
    Rgb onSurface{0.94F, 0.95F, 0.98F};
    float isDark = 1.0F;
};

inline Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    const float c = std::clamp(t, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * c,
        a[1] + (b[1] - a[1]) * c,
        a[2] + (b[2] - a[2]) * c,
    };
}

inline Rgb scaleRgb(const Rgb& c, float s) {
    return {
        std::clamp(c[0] * s, 0.0F, 1.5F),
        std::clamp(c[1] * s, 0.0F, 1.5F),
        std::clamp(c[2] * s, 0.0F, 1.5F),
    };
}

}  // namespace onebox::chinese_zodiac
