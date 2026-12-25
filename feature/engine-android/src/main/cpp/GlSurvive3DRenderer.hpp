#pragma once

#include <GLES3/gl3.h>

#include <cstddef>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 坚持 30 秒全屏沉浸式 3D 光学重力星盘渲染器（纯 GLSL ES 3.0，零位图依赖）
 *
 * 全屏 100% 透底呈现 App 实时壁纸/毛玻璃背景，无硬边框盒子：
 *   1. Stage Pass：悬浮 30 秒精密刻蚀光学星盘 + 边缘来袭微光预警 + 擦身/震爆焦散涟漪
 *      + 视口边缘危险呼吸晕 + 通关净化光波（带严格径向/计数 early-out）
 *   2. Fx Pass：球体双层解析软阴影 + 障碍高速彗尾 + 玩家丝滑光带尾迹 + 擦身引力光丝
 *   3. Orb Pass：实例化解析射线球体 PBR + 玩家 3D 陀螺仪护盾折射环（前后真 3D 遮挡）
 *      + 3 段擦身充能弧 + 防指尖遮挡准星环
 *   4. Particle Pass：擦身汇聚充能火花 + 护盾碎光粒子 + 通关星芒微粒
 */
class GlSurvive3DRenderer {
public:
    ~GlSurvive3DRenderer();

    void draw(const Survive3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadBuffer(GLuint vbo, std::size_t& capacity, const std::vector<float>& data);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint stageProgram_ = 0;
    GLuint fxProgram_ = 0;
    GLuint orbProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint quadVbo_ = 0;

    GLuint fxVao_ = 0;
    GLuint fxInstanceVbo_ = 0;
    std::size_t fxCapacity_ = 0;
    std::vector<float> fxData_;

    GLuint orbVao_ = 0;
    GLuint orbInstanceVbo_ = 0;
    std::size_t orbCapacity_ = 0;
    std::vector<float> orbData_;

    GLuint particleVao_ = 0;
    GLuint particleInstanceVbo_ = 0;
    std::size_t particleCapacity_ = 0;
    std::vector<float> particleData_;

    // Stage uniforms（零冗余，每一项均在着色器中消费）
    GLint stageResLoc_ = -1;
    GLint stagePxPerUnitLoc_ = -1;
    GLint stageWorldHalfLoc_ = -1;
    GLint stageDialLoc_ = -1;       // dialCenterZ, dialRadius, overlayDim, isDark
    GLint stageShakeLoc_ = -1;
    GLint stageParams0Loc_ = -1;    // time, progress, dangerLevel, difficultyBlend
    GLint stageParams1Loc_ = -1;    // phasePulse, winProgress, 0, 0
    GLint stagePrimaryLoc_ = -1;
    GLint stageOnPrimaryLoc_ = -1;
    GLint stageOnTertiaryLoc_ = -1;
    GLint stageOnNeutralLoc_ = -1;
    GLint stagePlayerLoc_ = -1;
    GLint stageRippleCountLoc_ = -1;
    GLint stageRipplesLoc_ = -1;
    GLint stageTelegraphCountLoc_ = -1;
    GLint stageTelegraphs0Loc_ = -1;
    GLint stageTelegraphs1Loc_ = -1;

    // Fx uniforms
    GLint fxResLoc_ = -1;
    GLint fxPxPerUnitLoc_ = -1;
    GLint fxShakeLoc_ = -1;
    GLint fxTopFeatherZLoc_ = -1;
    GLint fxIsDarkLoc_ = -1;

    // Orb uniforms
    GLint orbResLoc_ = -1;
    GLint orbPxPerUnitLoc_ = -1;
    GLint orbShakeLoc_ = -1;
    GLint orbTopFeatherZLoc_ = -1;
    GLint orbTimeLoc_ = -1;
    GLint orbIsDarkLoc_ = -1;
    GLint orbPlayerMeta0Loc_ = -1;  // shieldCount, nearMissCharge, chargeFlash, invincibleRatio
    GLint orbPlayerMeta1Loc_ = -1;  // touchActive, dangerLevel, 0, 0
    GLint orbPrimaryLoc_ = -1;
    GLint orbOnPrimaryLoc_ = -1;
    GLint orbSurfaceLoc_ = -1;
    GLint orbPlayerLoc_ = -1;

    // Particle uniforms
    GLint partResLoc_ = -1;
    GLint partPxPerUnitLoc_ = -1;
    GLint partShakeLoc_ = -1;
    GLint partIsDarkLoc_ = -1;
};

}  // namespace onebox::android
