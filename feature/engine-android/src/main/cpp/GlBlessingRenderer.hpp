#pragma once

#include <GLES3/gl3.h>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 祈福墙 2.5D 静室光影舞台 OpenGL ES 3.0 渲染器（懒加载、零贴图依赖、1.2M 像素离屏钳位）。
 *
 * 管线（标准 Premultiplied Alpha 透明叠加，无缝透出 OneBox 主题/玻璃底板）：
 *   Pass 1: 柔焦圣物光龛托底 + 宣纸/丝帛微纹 + 体积散射圣光束 + 卷曲青烟 + 4 槽位触点金光涟漪 + 长按蓄力聚气环
 *   Pass 2: GPU 实例化 56 枚景深灵光粒子（散景光斑 / 莲瓣 / 四角星芒 / 檀烟微絮）
 */
class GlBlessingRenderer {
public:
    ~GlBlessingRenderer();

    void draw(const Blessing3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void ensureInternalTarget(int targetW, int targetH);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint backdropProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint stageFbo_ = 0;
    GLuint stageTex_ = 0;
    int stageWidth_ = 0;
    int stageHeight_ = 0;

    // Backdrop uniforms
    GLint bdResolutionLoc_ = -1;
    GLint bdTimeLoc_ = -1;
    GLint bdArchetypeLoc_ = -1;
    GLint bdPrevArchetypeLoc_ = -1;
    GLint bdBlendLoc_ = -1;
    GLint bdHeroCenterLoc_ = -1;
    GLint bdHeroRadiusLoc_ = -1;
    GLint bdChargeLoc_ = -1;
    GLint bdPulseLoc_ = -1;
    GLint bdRitualLoc_ = -1;
    GLint bdIsDarkLoc_ = -1;
    GLint bdPrimaryLoc_ = -1;
    GLint bdSecondaryLoc_ = -1;
    GLint bdTertiaryLoc_ = -1;
    GLint bdSurfaceLoc_ = -1;
    GLint bdAccentLoc_ = -1;
    GLint bdRipplesLoc_ = -1;

    // Particle uniforms
    GLint ptResolutionLoc_ = -1;
    GLint ptIsDarkLoc_ = -1;
    GLint ptPrimaryLoc_ = -1;
    GLint ptTertiaryLoc_ = -1;
    GLint ptAccentLoc_ = -1;
    GLint ptHeroCenterLoc_ = -1;
    GLint ptHeroRadiusLoc_ = -1;
    GLint ptDataALoc_ = -1;
    GLint ptDataBLoc_ = -1;
};

}  // namespace onebox::android
