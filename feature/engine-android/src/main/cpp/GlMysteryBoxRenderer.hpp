#pragma once

#include <GLES3/gl3.h>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 功能盲盒 3D 纯代码 SDF 奇匣 OpenGL ES 3.0 渲染器（零贴图、1.2M 像素钳位、透明叠加）。
 *
 * 管线（标准 Premultiplied Alpha）：
 *   Pass 1: 主题柔光光晕、蓄力聚光环与触点涟漪
 *   Pass 2: 3D SDF 榫卯/琉璃奇匣雕塑（倒角盒身 + 可沿后铰链掀开的盒盖 + 悬浮内晶棱柱 + 接触软阴影）
 *   Pass 3: GPU 实例化 56 枚景深星芒/菱晶/散景光尘粒子
 */
class GlMysteryBoxRenderer {
public:
    ~GlMysteryBoxRenderer();

    void draw(const MysteryBox3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void ensureInternalTarget(int targetW, int targetH);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint backdropProgram_ = 0;
    GLuint boxProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint stageFbo_ = 0;
    GLuint stageTex_ = 0;
    int stageWidth_ = 0;
    int stageHeight_ = 0;

    // Backdrop uniforms
    GLint bdResolutionLoc_ = -1;
    GLint bdHeroCenterLoc_ = -1;
    GLint bdHeroRadiusLoc_ = -1;
    GLint bdChargeLoc_ = -1;
    GLint bdPulseLoc_ = -1;
    GLint bdRewardLoc_ = -1;
    GLint bdIsDarkLoc_ = -1;
    GLint bdPrimaryLoc_ = -1;
    GLint bdTertiaryLoc_ = -1;
    GLint bdRipplesLoc_ = -1;

    // 3D Box SDF uniforms
    GLint bxResolutionLoc_ = -1;
    GLint bxTimeLoc_ = -1;
    GLint bxYawLoc_ = -1;
    GLint bxPitchLoc_ = -1;
    GLint bxLidOpenLoc_ = -1;
    GLint bxChargeLoc_ = -1;
    GLint bxSquashLoc_ = -1;
    GLint bxPulseLoc_ = -1;
    GLint bxRewardLoc_ = -1;
    GLint bxHeroCenterLoc_ = -1;
    GLint bxIsDarkLoc_ = -1;
    GLint bxPrimaryLoc_ = -1;
    GLint bxSecondaryLoc_ = -1;
    GLint bxTertiaryLoc_ = -1;
    GLint bxSurfaceLoc_ = -1;

    // Particle uniforms
    GLint ptResolutionLoc_ = -1;
    GLint ptIsDarkLoc_ = -1;
    GLint ptPrimaryLoc_ = -1;
    GLint ptTertiaryLoc_ = -1;
    GLint ptRewardLoc_ = -1;
    GLint ptDataALoc_ = -1;
    GLint ptDataBLoc_ = -1;
};

}  // namespace onebox::android
