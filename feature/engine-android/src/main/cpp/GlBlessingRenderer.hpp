#pragma once

#include <GLES3/gl3.h>

#include <array>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 祈福墙 2.5D 静室光影 + 纯代码 3D SDF 雕塑 OpenGL ES 3.0 渲染器（懒加载、零贴图、1.2M 像素钳位）。
 *
 * 管线（标准 Premultiplied Alpha 透明叠加）：
 *   Pass 1: 透明舞台上的主题柔光与触点涟漪（上香模式抑制扩散光圈，交由檀烟涌动表现反馈）
 *   Pass 2: 按需懒编译特化 3D SDF 着色器，渲染 PBR 立体雕塑 + 接触阴影，财神前后分层抛洒金元宝
 *   Pass 3: GPU 实例化 56 枚景深灵光粒子 / 上香舒卷檀烟团
 */
class GlBlessingRenderer {
public:
    static constexpr int kArtifactCount = Blessing3DScene::kArtifactCount;

    ~GlBlessingRenderer();

    void draw(const Blessing3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    struct ArtifactProgram {
        bool attempted = false;
        GLuint program = 0;
        GLint resolutionLoc = -1;
        GLint timeLoc = -1;
        GLint yawLoc = -1;
        GLint pitchLoc = -1;
        GLint tapLoc = -1;
        GLint pulseLoc = -1;
        GLint squashLoc = -1;
        GLint chargeLoc = -1;
        GLint isDarkLoc = -1;
        GLint heroCenterLoc = -1;
        GLint zeroLoc = -1;
        GLint primaryLoc = -1;
        GLint secondaryLoc = -1;
        GLint tertiaryLoc = -1;
        GLint accentLoc = -1;
        // Incense 3D smoke surge bursts (artifactId == 1)
        GLint ripplesLoc = -1;
    };

    void drawWealthBurst(const Blessing3DScene& scene, float aspect, bool foreground);
    bool ensureInitialized();
    void ensureInternalTarget(int targetW, int targetH);
    ArtifactProgram* ensureArtifactProgram(int artifactId);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint backdropProgram_ = 0;
    GLuint particleProgram_ = 0;
    GLuint burstProgram_ = 0;
    GLint burstStageLoc_ = -1;
    GLint burstDataLoc_ = -1;
    GLint burstLayerLoc_ = -1;
    std::array<ArtifactProgram, kArtifactCount> artifactPrograms_{};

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
    GLint bdIsDarkLoc_ = -1;
    GLint bdSuppressRipplesLoc_ = -1;
    GLint bdPrimaryLoc_ = -1;
    GLint bdTertiaryLoc_ = -1;
    GLint bdAccentLoc_ = -1;
    GLint bdRipplesLoc_ = -1;

    // Particle uniforms
    GLint ptResolutionLoc_ = -1;
    GLint ptIsDarkLoc_ = -1;
    GLint ptPrimaryLoc_ = -1;
    GLint ptTertiaryLoc_ = -1;
    GLint ptAccentLoc_ = -1;
    GLint ptDataALoc_ = -1;
    GLint ptDataBLoc_ = -1;
};

}  // namespace onebox::android
