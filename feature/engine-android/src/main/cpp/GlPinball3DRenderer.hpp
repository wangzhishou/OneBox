#pragma once

#include <GLES3/gl3.h>

#include <cstddef>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 解压弹球（Kinetic Prism Pinball）OpenGL ES 3.0 程序化光学渲染器（零位图依赖）
 *
 * 支持 2D / 2.5D / 3D 无缝平滑切换（共享精确可逆单应透视投影，触控零漂移）：
 *   - 2D：纯正交极简平面琉璃，锐利通透
 *   - 2.5D：微倾斜浮雕立体 + 砖块/挡板折射侧壁厚边 + 方向软影
 *   - 3D：沉浸式斜角光学弹球台 + 深邃厚晶块挤出 + 透视台面微网格 + 悬空 PBR 球体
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
    GLint stageViewLoc_ = -1;      // perspectiveAmount, reliefAmount, fullBleed, 0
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
    GLint fxBoundsYLoc_ = -1;
    GLint fxViewLoc_ = -1;
    GLint fxShakeLoc_ = -1;
    GLint fxTimeLoc_ = -1;
    GLint fxIsDarkLoc_ = -1;

    // Brick & Paddle uniforms
    GLint brickResLoc_ = -1;
    GLint brickTransformLoc_ = -1;
    GLint brickBoundsYLoc_ = -1;
    GLint brickViewLoc_ = -1;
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
    GLint orbBoundsYLoc_ = -1;
    GLint orbViewLoc_ = -1;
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
    GLint partBoundsYLoc_ = -1;
    GLint partViewLoc_ = -1;
    GLint partShakeLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partIsDarkLoc_ = -1;
};

}  // namespace onebox::android
