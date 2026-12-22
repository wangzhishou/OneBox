#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 全屏 3D 星座深空 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 仅在 Starfield3DScene 激活时编译 Shader 与分配缓冲，对其他引擎页面零开销。
 * 管线顺序：3D 射线星云/银河背景 → 发光星座/黄道星环 3D 线段 → 真实星等/色温/衍射星芒星点 → 引力粒子流。
 */
class GlStarfieldRenderer {
public:
    ~GlStarfieldRenderer();

    void draw(const Starfield3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadStars(const Starfield3DScene& scene);
    void uploadLines(const Starfield3DScene& scene);
    void uploadParticles(const Starfield3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint nebulaProgram_ = 0;
    GLuint starProgram_ = 0;
    GLuint lineProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint emptyVao_ = 0;

    GLuint noiseTexture_ = 0;
    GLuint backgroundVao_ = 0;
    GLuint backgroundVbo_ = 0;
    GLsizei backgroundCount_ = 0;

    GLuint starVao_ = 0;
    GLuint starVbo_ = 0;
    std::uint64_t uploadedStarsRev_ = 0;
    GLsizei starCount_ = 0;

    GLuint lineVao_ = 0;
    GLuint lineVbo_ = 0;
    std::uint64_t uploadedLinesRev_ = 0;
    GLsizei lineVertexCount_ = 0;
    std::vector<float> lineExpanded_;

    GLuint particleVao_ = 0;
    GLuint particleVbo_ = 0;
    std::uint64_t uploadedParticlesRev_ = 0;
    GLsizei particleCount_ = 0;

    // Nebula uniforms
    GLint nebCamForwardLoc_ = -1;
    GLint nebCamRightLoc_ = -1;
    GLint nebCamUpLoc_ = -1;
    GLint nebTanHalfFovLoc_ = -1;
    GLint nebAspectLoc_ = -1;
    GLint nebNoiseLoc_ = -1;
    GLint nebIntensityLoc_ = -1;
    GLint nebWarpLoc_ = -1;
    GLint nebBgColorLoc_ = -1;
    GLint nebPrimaryLoc_ = -1;
    GLint nebSecondaryLoc_ = -1;
    GLint nebTertiaryLoc_ = -1;

    // Star uniforms
    GLint starViewProjLoc_ = -1;
    GLint starTimeLoc_ = -1;
    GLint starPixelScaleLoc_ = -1;
    GLint starWarpLoc_ = -1;
    GLint starBackgroundLoc_ = -1;
    GLint starCoreColorLoc_ = -1;

    // Line uniforms
    GLint lineViewProjLoc_ = -1;
    GLint lineViewportLoc_ = -1;
    GLint linePixelRatioLoc_ = -1;

    // Particle uniforms
    GLint partViewProjLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partPixelScaleLoc_ = -1;
};

}  // namespace onebox::android
