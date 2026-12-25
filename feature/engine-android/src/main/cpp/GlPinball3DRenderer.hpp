#pragma once

#include <GLES3/gl3.h>

#include <cstddef>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 解压弹球（Kinetic Prism Pinball）OpenGL ES 3.0 程序化光学渲染器（零位图依赖）
 *
 * 全屏 100% 透底（Premultiplied Alpha）呈现 OneBox 实时壁纸/玻璃底板：
 *   1. Stage Pass：极细蚀刻光学轨道边框 + 底部危险呼吸晕 + 焦散涟漪/炸弹双环/清关净化波（带严格 Early-Out）
 *   2. Fx Pass：砖阵/挡板/球体方向软阴影 + 弹球流体彗尾 + 激光折射瞄准线与靶心微环
 *   3. Brick & Paddle Pass：3D 斜切倒角琉璃釉瓷砖（含分裂棱晶、变大双环、炸弹暖核、裂纹装甲）+ 真 3D 胶囊玻璃挡板
 *   4. Orb Pass：实例化解析射线 PBR 琉璃球体 + 变大态 3D 陀螺仪折射环（真前后深度遮挡）
 *   5. Particle Pass：翻面闪光菱形玻璃碎屑 + 四角光学星芒火花
 */
class GlPinball3DRenderer {
public:
    ~GlPinball3DRenderer();

    void draw(const Pinball3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadBuffer(GLuint vbo, std::size_t& capacity, const std::vector<float>& data);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint stageProgram_ = 0;
    GLuint fxProgram_ = 0;
    GLuint brickProgram_ = 0;
    GLuint orbProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint quadVbo_ = 0;

    GLuint fxVao_ = 0;
    GLuint fxInstanceVbo_ = 0;
    std::size_t fxCapacity_ = 0;
    std::vector<float> fxData_;

    GLuint brickVao_ = 0;
    GLuint brickInstanceVbo_ = 0;
    std::size_t brickCapacity_ = 0;
    std::vector<float> brickData_;

    GLuint orbVao_ = 0;
    GLuint orbInstanceVbo_ = 0;
    std::size_t orbCapacity_ = 0;
    std::vector<float> orbData_;

    GLuint particleVao_ = 0;
    GLuint particleInstanceVbo_ = 0;
    std::size_t particleCapacity_ = 0;
    std::vector<float> particleData_;

    // Stage uniforms
    GLint stageResLoc_ = -1;
    GLint stageTransformLoc_ = -1; // originPxX, originPxY, pxPerUnit, worldWidth
    GLint stageBoundsYLoc_ = -1;   // worldMinY, worldMaxY, overlayDim, isDark
    GLint stageShakeLoc_ = -1;
    GLint stageParams0Loc_ = -1;   // time, comboIntensity, dangerPulse, winProgress
    GLint stagePrimaryLoc_ = -1;
    GLint stageOnPrimaryLoc_ = -1;
    GLint stageOnTertiaryLoc_ = -1;
    GLint stageOnNeutralLoc_ = -1;
    GLint stageErrorInkLoc_ = -1;
    GLint stageRippleCountLoc_ = -1;
    GLint stageRipplesLoc_ = -1;

    // Fx uniforms
    GLint fxResLoc_ = -1;
    GLint fxTransformLoc_ = -1;
    GLint fxShakeLoc_ = -1;
    GLint fxTimeLoc_ = -1;
    GLint fxIsDarkLoc_ = -1;

    // Brick & Paddle uniforms
    GLint brickResLoc_ = -1;
    GLint brickTransformLoc_ = -1;
    GLint brickShakeLoc_ = -1;
    GLint brickTimeLoc_ = -1;
    GLint brickIsDarkLoc_ = -1;
    GLint brickOverlayDimLoc_ = -1;
    GLint brickSurfaceLoc_ = -1;
    GLint brickPrimaryLoc_ = -1;
    GLint brickErrorInkLoc_ = -1;

    // Orb uniforms
    GLint orbResLoc_ = -1;
    GLint orbTransformLoc_ = -1;
    GLint orbShakeLoc_ = -1;
    GLint orbTimeLoc_ = -1;
    GLint orbIsDarkLoc_ = -1;
    GLint orbOverlayDimLoc_ = -1;
    GLint orbPrimaryLoc_ = -1;
    GLint orbTertiaryLoc_ = -1;
    GLint orbSurfaceLoc_ = -1;

    // Particle uniforms
    GLint partResLoc_ = -1;
    GLint partTransformLoc_ = -1;
    GLint partShakeLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partIsDarkLoc_ = -1;
};

}  // namespace onebox::android
