#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 十二生肖立体手办 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 仅在 Zodiac3DScene 激活时初始化着色器与缓冲，对其他引擎页面零开销。
 * 管线顺序：透明清深度 -> 接触阴影 -> 生肖 SDF -> 互动粒子。干支信息由 Compose 层承载。
 */
class GlZodiacRenderer {
public:
    ~GlZodiacRenderer();

    void draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadParticles(const Zodiac3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint shadowProgram_ = 0;
    GLuint mascotProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint particleVao_ = 0;
    GLuint particleVbo_ = 0;
    std::uint64_t uploadedParticlesRev_ = 0;
    GLsizei particleCount_ = 0;

    // 接触阴影 uniforms
    GLint shadowViewProjLoc_ = -1;
    GLint shadowPlacementLoc_ = -1;
    GLint shadowTintLoc_ = -1;

    // SDF Mascot Raymarching uniforms
    GLint mascotViewProjLoc_ = -1;
    GLint mascotCamPosLoc_ = -1;
    GLint mascotCamForwardLoc_ = -1;
    GLint mascotCamRightLoc_ = -1;
    GLint mascotCamUpLoc_ = -1;
    GLint mascotTanHalfFovLoc_ = -1;
    GLint mascotAspectLoc_ = -1;
    GLint mascotTimeLoc_ = -1;
    GLint mascotIsDarkLoc_ = -1;
    GLint mascotKeyLightLoc_ = -1;
    GLint mascotRimLightLoc_ = -1;
    GLint mascotAmbientLoc_ = -1;
    GLint mascotShadowLoc_ = -1;
    GLint mascotIdLoc_ = -1;
    GLint mascotOriginLoc_ = -1;
    GLint mascotTransformLoc_ = -1; // x=yaw, y=scale, z=squash, w=blink
    GLint mascotAnimLoc_ = -1;      // x=energyGlow, y=animPhase, z=earSwing, w=tailWag
    GLint mascotPoseLoc_ = -1;      // x=leftPaw, y=rightPaw, z=mouth, w=lean
    GLint mascotGazeLoc_ = -1;
    GLint mascotHeadLoc_ = -1;
    GLint mascotPixelLoc_ = -1;
    GLint mascotPrimaryLoc_ = -1;
    GLint mascotSecondaryLoc_ = -1;
    GLint mascotAccentLoc_ = -1;
    GLint mascotCreamLoc_ = -1;
    GLint mascotInkLoc_ = -1;

    // Particle uniforms
    GLint partViewProjLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partPixelScaleLoc_ = -1;
    GLint partIsDarkLoc_ = -1;
};

}  // namespace onebox::android
