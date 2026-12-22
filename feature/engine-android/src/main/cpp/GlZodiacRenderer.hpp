#pragma once

#include <GLES3/gl3.h>

#include <array>
#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 十二生肖立体手办 OpenGL ES 3.0 渲染器（懒加载 + 按生肖特化着色器缓存）
 *
 * 仅在 Zodiac3DScene 激活时初始化公共着色器与缓冲，12 只生肖的 SDF 着色器各自按需编译并缓存，
 * 避免 12 合 1 巨型 uber-shader 在 Adreno 等移动 GPU 编译器中耗时过长。
 * 管线顺序：透明清深度 -> 接触阴影 -> 生肖 SDF -> 互动粒子。干支信息由 Compose 层承载。
 */
class GlZodiacRenderer {
public:
    static constexpr std::size_t kZodiacCount = 12;

    ~GlZodiacRenderer();

    void draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    struct MascotProgram {
        GLuint program = 0;
        bool attempted = false;

        GLint viewProjLoc = -1;
        GLint camPosLoc = -1;
        GLint camForwardLoc = -1;
        GLint camRightLoc = -1;
        GLint camUpLoc = -1;
        GLint tanHalfFovLoc = -1;
        GLint aspectLoc = -1;
        GLint timeLoc = -1;
        GLint isDarkLoc = -1;
        GLint keyLightLoc = -1;
        GLint rimLightLoc = -1;
        GLint ambientLoc = -1;
        GLint shadowLoc = -1;
        GLint zeroLoc = -1;
        GLint originLoc = -1;
        GLint transformLoc = -1; // x=yaw, y=scale, z=squash, w=blink
        GLint animLoc = -1;      // x=energyGlow, y=animPhase, z=earSwing, w=tailWag
        GLint poseLoc = -1;      // x=leftPaw, y=rightPaw, z=mouth, w=lean
        GLint gazeLoc = -1;
        GLint headLoc = -1;
        GLint pixelLoc = -1;
        GLint primaryLoc = -1;
        GLint secondaryLoc = -1;
        GLint accentLoc = -1;
        GLint creamLoc = -1;
        GLint inkLoc = -1;
    };

    bool ensureInitialized();
    const MascotProgram* ensureMascotProgram(int zodiacIndex);
    bool ensureOffscreenTarget(int width, int height);
    void destroyOffscreenTarget();
    void uploadParticles(const Zodiac3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint shadowProgram_ = 0;
    GLuint particleProgram_ = 0;
    GLuint blitProgram_ = 0;
    std::array<MascotProgram, kZodiacCount> mascotPrograms_{};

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

    // Particle uniforms
    GLint partViewProjLoc_ = -1;
    GLint partTimeLoc_ = -1;
    GLint partPixelScaleLoc_ = -1;
    GLint partIsDarkLoc_ = -1;

    // 高分屏缩放合成 uniform
    GLint blitTexLoc_ = -1;
};

}  // namespace onebox::android
