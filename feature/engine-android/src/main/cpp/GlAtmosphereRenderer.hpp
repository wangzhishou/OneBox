#pragma once

#include <GLES3/gl3.h>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 程序化 3D 大气层 / 等高线山脊 / 天气粒子 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 零贴图、零 VBO 上传开销，仅在 Atmosphere3DScene 激活时编译着色器。
 * 管线：
 *   1. 全屏大气散射穹顶 + 动态体积云 + 高海拔星空 + 4 层视差等高线山脊
 *   2. GPU 实例化天气粒子（风倾雨丝 / 双层景深雪片 / 高空静谧微尘）
 */
class GlAtmosphereRenderer {
public:
    ~GlAtmosphereRenderer();

    void draw(const Atmosphere3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint skyProgram_ = 0;
    GLuint particleProgram_ = 0;

    // Sky + terrain uniforms
    GLint skyResolutionLoc_ = -1;
    GLint skyTimeLoc_ = -1;
    GLint skyAltitudeLoc_ = -1;
    GLint skySunElevLoc_ = -1;
    GLint skyCloudCoverLoc_ = -1;
    GLint skyWeatherTypeLoc_ = -1;
    GLint skyWindSpeedLoc_ = -1;
    GLint skyHumidityLoc_ = -1;
    GLint skyTiltLoc_ = -1;
    GLint skyScrollLoc_ = -1;
    GLint skyHeroCenterLoc_ = -1;
    GLint skyHeroRadiusLoc_ = -1;
    GLint skyIsDarkLoc_ = -1;
    GLint skyPrimaryLoc_ = -1;
    GLint skySecondaryLoc_ = -1;
    GLint skyTertiaryLoc_ = -1;
    GLint skySurfaceLoc_ = -1;

    // Particle uniforms
    GLint partResolutionLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partWeatherTypeLoc_ = -1;
    GLint partWindSpeedLoc_ = -1;
    GLint partWindDirLoc_ = -1;
    GLint partTiltLoc_ = -1;
    GLint partTintLoc_ = -1;
};

}  // namespace onebox::android
