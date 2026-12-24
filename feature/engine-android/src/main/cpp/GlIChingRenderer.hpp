#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 易经六爻 3D 纯代码 SDF 铜钱渲染器（零图片资源，懒加载）
 *
 * 参照 GlZodiacRenderer 架构：
 *   1. 透明清深度 + 高分屏自适应像素预算（平板稳跑高刷）
 *   2. 地面柔和接触阴影（随腾空高度扩散变淡）
 *   3. 纯代码 GLSL SDF 3D 立体古钱（真实厚度、圆润倒角、真实镂空方孔、正面经卦浮雕、背面水波纹），
 *      釉色与光影 100% 跟随 MaterialTheme.colorScheme 动态变化，配合 glScissor 跳过空白像素
 *   4. 落桌/互动主题星芒粒子
 */
class GlIChingRenderer {
public:
    ~GlIChingRenderer();

    void draw(const IChing3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    bool ensureOffscreenTarget(int width, int height);
    void destroyOffscreenTarget();
    void uploadParticles(const IChing3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint shadowProgram_ = 0;
    GLuint coinProgram_ = 0;
    GLuint particleProgram_ = 0;
    GLuint blitProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint particleVao_ = 0;
    GLuint particleVbo_ = 0;
    std::uint64_t uploadedParticlesRev_ = 0;
    GLsizei particleCount_ = 0;

    GLuint offscreenFbo_ = 0;
    GLuint offscreenColorTex_ = 0;
    GLuint offscreenDepthRb_ = 0;
    int offscreenWidth_ = 0;
    int offscreenHeight_ = 0;

    // 接触阴影 uniforms
    GLint shadowViewProjLoc_ = -1;
    GLint shadowPlacementLoc_ = -1;
    GLint shadowTintLoc_ = -1;

    // 3D SDF 铜钱 uniforms
    GLint coinViewProjLoc_ = -1;
    GLint coinCamPosLoc_ = -1;
    GLint coinCamForwardLoc_ = -1;
    GLint coinCamRightLoc_ = -1;
    GLint coinCamUpLoc_ = -1;
    GLint coinTanHalfFovLoc_ = -1;
    GLint coinAspectLoc_ = -1;
    GLint coinPixelLoc_ = -1;
    GLint coinIsDarkLoc_ = -1;
    GLint coinOriginLoc_ = -1;
    GLint coinInvRotLoc_ = -1;
    GLint coinParamsLoc_ = -1;      // x=scale, y=emblem, z=glowBoost, w=squash
    GLint coinPrimaryLoc_ = -1;
    GLint coinPrimaryContLoc_ = -1;
    GLint coinOnPrimaryContLoc_ = -1;
    GLint coinSecondaryLoc_ = -1;
    GLint coinSecondaryContLoc_ = -1;
    GLint coinTertiaryLoc_ = -1;
    GLint coinSurfaceContLoc_ = -1;
    GLint coinOnSurfaceLoc_ = -1;

    // 粒子 uniforms
    GLint partViewProjLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partPixelScaleLoc_ = -1;
    GLint partIsDarkLoc_ = -1;

    // 高分屏缩放合成 uniform
    GLint blitTexLoc_ = -1;
};

}  // namespace onebox::android
