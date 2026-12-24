#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 易经六爻 3D 纯代码 SDF 铜钱渲染器（零图片资源，懒加载）
 *
 *   1. 透明清深度 + 高分屏自适应像素预算（平板稳跑 60fps）
 *   2. 合一八卦案盘 Pass：极克制同心刻环 + 6 段起卦进度光弧 + 触地声波涟漪 + 柔和接触阴影（单次 DrawCall）
 *   3. 纯代码 GLSL SDF PBR 立体古钱（sRGB-Linear、GGX 缎面高光、程序化微砂法线、Crevice AO 雕刻纵深、
 *      正反面材质分阶与真实镂空方孔），配合 glScissor 跳过空白像素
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

    GLuint floorProgram_ = 0;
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

    // 合一案盘 + 接触阴影 + 进度弧 + 涟漪 uniforms
    GLint floorViewProjLoc_ = -1;
    GLint floorPlaneLoc_ = -1;          // x=floorY, y=halfExtent, z=time, w=isDark
    GLint floorProgressLoc_ = -1;       // x=completedLines, y=revealProgress
    GLint floorPrimaryLoc_ = -1;
    GLint floorTertiaryLoc_ = -1;
    GLint floorOnSurfaceLoc_ = -1;
    GLint floorCoinShadow0Loc_ = -1;    // x,z,radius,alpha
    GLint floorCoinShadow1Loc_ = -1;
    GLint floorCoinShadow2Loc_ = -1;
    GLint floorRipple0Loc_ = -1;        // x,z,age
    GLint floorRipple1Loc_ = -1;
    GLint floorRipple2Loc_ = -1;

    // 3D SDF PBR 铜钱 uniforms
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
    GLint coinOnSecondaryContLoc_ = -1;
    GLint coinTertiaryLoc_ = -1;
    GLint coinTertiaryContLoc_ = -1;
    GLint coinOnTertiaryContLoc_ = -1;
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
