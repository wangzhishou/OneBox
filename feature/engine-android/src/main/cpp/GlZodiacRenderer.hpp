#pragma once

#include <GLES3/gl3.h>

#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 十二生肖 3D 干支浑天仪 & 萌酷立体手办 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 仅在 Zodiac3DScene 激活时初始化着色器与缓冲，对其他引擎页面零开销。
 * 管线顺序：透明清深度 -> 潮玩玉瓷+菲涅尔流光 3D 实体 Mesh -> 抗锯齿 3D 能量法阵线带 -> 五行灵气 3D 粒子。
 */
class GlZodiacRenderer {
public:
    ~GlZodiacRenderer();

    void draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadMesh(const Zodiac3DScene& scene);
    void uploadLines(const Zodiac3DScene& scene);
    void uploadParticles(const Zodiac3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint meshProgram_ = 0;
    GLuint mascotProgram_ = 0;
    GLuint lineProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint meshVao_ = 0;
    GLuint meshVbo_ = 0;
    GLuint meshIbo_ = 0;
    std::uint64_t uploadedMeshRev_ = 0;
    GLsizei meshIndexCount_ = 0;

    GLuint lineVao_ = 0;
    GLuint lineVbo_ = 0;
    std::uint64_t uploadedLinesRev_ = 0;
    GLsizei lineVertexCount_ = 0;
    std::vector<float> lineExpanded_;

    GLuint particleVao_ = 0;
    GLuint particleVbo_ = 0;
    std::uint64_t uploadedParticlesRev_ = 0;
    GLsizei particleCount_ = 0;

    // Mesh uniforms
    GLint meshViewProjLoc_ = -1;
    GLint meshCameraPosLoc_ = -1;
    GLint meshTimeLoc_ = -1;
    GLint meshIsDarkLoc_ = -1;
    GLint meshKeyLightColorLoc_ = -1;
    GLint meshRimLightColorLoc_ = -1;
    GLint meshAmbientTintLoc_ = -1;
    GLint meshContactLoc_ = -1;
    GLint meshShadowTintLoc_ = -1;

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

    // Line uniforms
    GLint lineViewProjLoc_ = -1;
    GLint lineViewportLoc_ = -1;
    GLint linePixelRatioLoc_ = -1;

    // Particle uniforms
    GLint partViewProjLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partPixelScaleLoc_ = -1;
    GLint partIsDarkLoc_ = -1;
};

}  // namespace onebox::android
