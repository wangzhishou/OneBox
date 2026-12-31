#include "GlPinball3DRenderer.hpp"
#include "onebox/renderer/PinballProjection.hpp"

#include "pinball/StageShader.hpp"
#include "pinball/FxShader.hpp"
#include "pinball/BrickShader.hpp"
#include "pinball/OrbShader.hpp"
#include "pinball/ParticleShader.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxPinball3D";

GLuint compileShader(GLenum type, const char* src) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Shader compile error: %s", log);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

GLuint linkProgram(const char* vertSrc, const char* fragSrc) {
    GLuint v = compileShader(GL_VERTEX_SHADER, vertSrc);
    GLuint f = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (!v || !f) {
        if (v) glDeleteShader(v);
        if (f) glDeleteShader(f);
        return 0;
    }
    GLuint program = glCreateProgram();
    glAttachShader(program, v);
    glAttachShader(program, f);
    glLinkProgram(program);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint ok = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(program, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(program);
        return 0;
    }
    return program;
}

}  // namespace

GlPinball3DRenderer::~GlPinball3DRenderer() {
    destroy();
}

void GlPinball3DRenderer::createNoiseTexture() {
    // 64x64 程序化无缝磨砂抖动纹理（4KB 显存，0KB APK 增量），消除渐变色带并增强玻璃质感
    std::array<std::uint8_t, 64 * 64> pixels{};
    for (int y = 0; y < 64; ++y) {
        for (int x = 0; x < 64; ++x) {
            const float v = std::fmod(52.9829189F * std::fmod(0.06711056F * x + 0.00583715F * y, 1.0F), 1.0F);
            pixels[static_cast<std::size_t>(y * 64 + x)] = static_cast<std::uint8_t>(std::clamp(v, 0.0F, 1.0F) * 255.0F);
        }
    }
    glGenTextures(1, &noiseTexture_);
    glBindTexture(GL_TEXTURE_2D, noiseTexture_);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, 64, 64, 0, GL_RED, GL_UNSIGNED_BYTE, pixels.data());
    glBindTexture(GL_TEXTURE_2D, 0);
}

bool GlPinball3DRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    stageProgram_ = linkProgram(pinball_shader::kFullscreenVert, pinball_shader::kStageFrag);
    fxProgram_ = linkProgram(pinball_shader::kFxVert, pinball_shader::kFxFrag);
    brickProgram_ = linkProgram(pinball_shader::kBrickVert, pinball_shader::kBrickFrag);
    orbProgram_ = linkProgram(pinball_shader::kOrbVert, pinball_shader::kOrbFrag);
    particleProgram_ = linkProgram(pinball_shader::kParticleVert, pinball_shader::kParticleFrag);
    if (!stageProgram_ || !fxProgram_ || !brickProgram_ || !orbProgram_ || !particleProgram_) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    createNoiseTexture();

    stageResLoc_ = glGetUniformLocation(stageProgram_, "uResolution");
    stageTransformLoc_ = glGetUniformLocation(stageProgram_, "uTransform");
    stageBoundsYLoc_ = glGetUniformLocation(stageProgram_, "uBoundsY");
    stageViewLoc_ = glGetUniformLocation(stageProgram_, "uView");
    stageShakeLoc_ = glGetUniformLocation(stageProgram_, "uShake");
    stageParams0Loc_ = glGetUniformLocation(stageProgram_, "uParams0");
    stageParams1Loc_ = glGetUniformLocation(stageProgram_, "uParams1");
    stagePrimaryLoc_ = glGetUniformLocation(stageProgram_, "uPrimary");
    stageOnPrimaryLoc_ = glGetUniformLocation(stageProgram_, "uOnPrimary");
    stageOnTertiaryLoc_ = glGetUniformLocation(stageProgram_, "uOnTertiary");
    stageOnNeutralLoc_ = glGetUniformLocation(stageProgram_, "uOnNeutral");
    stageErrorInkLoc_ = glGetUniformLocation(stageProgram_, "uErrorInk");
    stageRippleCountLoc_ = glGetUniformLocation(stageProgram_, "uRippleCount");
    stageRipplesLoc_ = glGetUniformLocation(stageProgram_, "uRipples");
    stageNoiseTexLoc_ = glGetUniformLocation(stageProgram_, "uNoiseTex");

    fxResLoc_ = glGetUniformLocation(fxProgram_, "uResolution");
    fxTransformLoc_ = glGetUniformLocation(fxProgram_, "uTransform");
    fxBoundsYLoc_ = glGetUniformLocation(fxProgram_, "uBoundsY");
    fxViewLoc_ = glGetUniformLocation(fxProgram_, "uView");
    fxShakeLoc_ = glGetUniformLocation(fxProgram_, "uShake");
    fxTimeLoc_ = glGetUniformLocation(fxProgram_, "uTime");
    fxIsDarkLoc_ = glGetUniformLocation(fxProgram_, "uIsDark");

    brickResLoc_ = glGetUniformLocation(brickProgram_, "uResolution");
    brickTransformLoc_ = glGetUniformLocation(brickProgram_, "uTransform");
    brickBoundsYLoc_ = glGetUniformLocation(brickProgram_, "uBoundsY");
    brickViewLoc_ = glGetUniformLocation(brickProgram_, "uView");
    brickShakeLoc_ = glGetUniformLocation(brickProgram_, "uShake");
    brickTimeLoc_ = glGetUniformLocation(brickProgram_, "uTime");
    brickIsDarkLoc_ = glGetUniformLocation(brickProgram_, "uIsDark");
    brickOverlayDimLoc_ = glGetUniformLocation(brickProgram_, "uOverlayDim");
    brickSurfaceLoc_ = glGetUniformLocation(brickProgram_, "uSurface");
    brickPrimaryLoc_ = glGetUniformLocation(brickProgram_, "uPrimary");
    brickErrorInkLoc_ = glGetUniformLocation(brickProgram_, "uErrorInk");
    brickNoiseTexLoc_ = glGetUniformLocation(brickProgram_, "uNoiseTex");

    orbResLoc_ = glGetUniformLocation(orbProgram_, "uResolution");
    orbTransformLoc_ = glGetUniformLocation(orbProgram_, "uTransform");
    orbBoundsYLoc_ = glGetUniformLocation(orbProgram_, "uBoundsY");
    orbViewLoc_ = glGetUniformLocation(orbProgram_, "uView");
    orbShakeLoc_ = glGetUniformLocation(orbProgram_, "uShake");
    orbTimeLoc_ = glGetUniformLocation(orbProgram_, "uTime");
    orbIsDarkLoc_ = glGetUniformLocation(orbProgram_, "uIsDark");
    orbOverlayDimLoc_ = glGetUniformLocation(orbProgram_, "uOverlayDim");
    orbPrimaryLoc_ = glGetUniformLocation(orbProgram_, "uPrimary");
    orbTertiaryLoc_ = glGetUniformLocation(orbProgram_, "uTertiary");
    orbSurfaceLoc_ = glGetUniformLocation(orbProgram_, "uSurface");

    partResLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    partTransformLoc_ = glGetUniformLocation(particleProgram_, "uTransform");
    partBoundsYLoc_ = glGetUniformLocation(particleProgram_, "uBoundsY");
    partViewLoc_ = glGetUniformLocation(particleProgram_, "uView");
    partShakeLoc_ = glGetUniformLocation(particleProgram_, "uShake");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);

    constexpr std::array<float, 12> quad{
        -0.5F, -0.5F,  0.5F, -0.5F, -0.5F, 0.5F,
        -0.5F,  0.5F,  0.5F, -0.5F,  0.5F, 0.5F,
    };
    glGenBuffers(1, &quadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad.data(), GL_STATIC_DRAW);

    glGenVertexArrays(1, &fxVao_);
    glBindVertexArray(fxVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &fxInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, fxInstanceVbo_);
    constexpr GLsizei fxStride = 12 * sizeof(float);
    for (GLuint loc = 1; loc <= 3; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, fxStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &brickVao_);
    glBindVertexArray(brickVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &brickInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, brickInstanceVbo_);
    constexpr GLsizei brickStride = 16 * sizeof(float);
    for (GLuint loc = 1; loc <= 4; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, brickStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &orbVao_);
    glBindVertexArray(orbVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &orbInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, orbInstanceVbo_);
    constexpr GLsizei orbStride = 16 * sizeof(float);
    for (GLuint loc = 1; loc <= 4; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, orbStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &particleVao_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &particleInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, particleInstanceVbo_);
    constexpr GLsizei partStride = 9 * sizeof(float);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, partStride, nullptr);
    glVertexAttribDivisor(1, 1);
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(2, 1);
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(8 * sizeof(float)));
    glVertexAttribDivisor(3, 1);

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

void GlPinball3DRenderer::uploadBuffer(GLuint vbo, std::size_t& capacity, const std::vector<float>& data) {
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    if (data.size() > capacity) {
        capacity = std::max(data.size(), capacity * 2);
    }
    // Buffer Orphaning：避免 GPU 仍在消费上一帧 VBO 时发生隐式管线同步阻塞
    const GLsizeiptr capBytes = static_cast<GLsizeiptr>(capacity * sizeof(float));
    const GLsizeiptr byteSize = static_cast<GLsizeiptr>(data.size() * sizeof(float));
    glBufferData(GL_ARRAY_BUFFER, capBytes, nullptr, GL_STREAM_DRAW);
    glBufferSubData(GL_ARRAY_BUFFER, 0, byteSize, data.data());
}

void GlPinball3DRenderer::draw(const Pinball3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    const float fW = static_cast<float>(std::max(1, width));
    const float fH = static_cast<float>(std::max(1, height));
    const auto [originPxX, originPxY, pxPerUnit] = PinballProjection::fit(
        fW, fH, scene.worldWidth, scene.worldMinY, scene.worldMaxY,
        scene.fullBleed > 0.5F, scene.safeTopNorm, scene.safeBottomNorm
    );

    const float persp = std::clamp(scene.perspectiveAmount, 0.0F, 1.0F);
    const float relief = std::clamp(scene.reliefAmount, 0.0F, 1.0F);
    const float scaleY = PinballProjection::verticalScale(persp);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, noiseTexture_);

    // ─── Pass 1: 透底光学舞台聚光池 + 护盾光膜 + 连击流光条 + 焦散涟漪 ───
    glDisable(GL_BLEND);
    glUseProgram(stageProgram_);
    glUniform2f(stageResLoc_, fW, fH);
    glUniform4f(stageTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
    glUniform4f(stageBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
    glUniform4f(stageViewLoc_, persp, relief, scene.fullBleed, scaleY);
    glUniform2f(stageShakeLoc_, scene.shakeX, scene.shakeY);
    glUniform4f(stageParams0Loc_, scene.time, scene.comboIntensity, scene.dangerPulse, scene.winProgress);
    glUniform4f(stageParams1Loc_, scene.comboProgress, scene.shieldCharges, scene.shieldFlash, scene.fastForward);
    glUniform4fv(stagePrimaryLoc_, 1, scene.primaryContainer.data());
    glUniform4fv(stageOnPrimaryLoc_, 1, scene.onPrimaryContainer.data());
    glUniform4fv(stageOnTertiaryLoc_, 1, scene.onTertiaryContainer.data());
    glUniform4fv(stageOnNeutralLoc_, 1, scene.onNeutralContainer.data());
    glUniform4fv(stageErrorInkLoc_, 1, scene.errorInk.data());
    glUniform1i(stageNoiseTexLoc_, 0);

    const int rippleCount = static_cast<int>(std::min<std::uint32_t>(scene.rippleCount, Pinball3DScene::kMaxRipples));
    glUniform1i(stageRippleCountLoc_, rippleCount);
    if (rippleCount > 0) {
        std::array<float, Pinball3DScene::kMaxRipples * 4> rippleArr{};
        for (int i = 0; i < rippleCount; ++i) {
            rippleArr[i * 4 + 0] = scene.ripples[i].x;
            rippleArr[i * 4 + 1] = scene.ripples[i].y;
            rippleArr[i * 4 + 2] = scene.ripples[i].ageSeconds;
            rippleArr[i * 4 + 3] = scene.ripples[i].kind;
        }
        glUniform4fv(stageRipplesLoc_, rippleCount, rippleArr.data());
    }
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // ─── Pass 2: 软阴影 + 彗尾 + 光纤瞄准束 + 十字棱光束 ───
    fxData_.clear();
    const std::array<float, 3> shadowTint = scene.isDarkTheme > 0.5F
        ? std::array<float, 3>{0.01F, 0.015F, 0.03F}
        : std::array<float, 3>{
            scene.onNeutralContainer[0] * 0.36F,
            scene.onNeutralContainer[1] * 0.40F,
            scene.onNeutralContainer[2] * 0.50F,
        };
    const float stageFade = 1.0F - std::clamp(scene.overlayDim, 0.0F, 1.0F) * 0.76F;
    const float shadowScale = 0.35F + 0.65F * relief;
    const float brickShadowAlpha = (scene.isDarkTheme > 0.5F ? 0.30F : 0.14F) * stageFade * shadowScale;
    const float ballShadowAlpha = (scene.isDarkTheme > 0.5F ? 0.44F : 0.22F) * stageFade * shadowScale;

    auto pushFx = [&](float x, float y, float hx, float hy, float angle, float kind, float alpha, float extra,
                      float r, float g, float b) {
        fxData_.insert(fxData_.end(), {x, y, hx, hy, angle, kind, alpha, extra, r, g, b, 1.0F});
    };

    // 仅给焦点道具砖和挡板投射轻柔接触阴影，普通砖保持极速洁净
    for (const auto& b : scene.bricks) {
        if (b.appear <= 0.05F || b.kind < 0.5F || (b.kind > 4.5F && b.kind < 5.5F)) continue;
        const bool isPaddle = b.kind > 5.5F && b.kind < 6.5F;
        const float offX = (isPaddle ? 1.6F : 0.9F) * (0.45F + 0.80F * relief);
        const float offY = (isPaddle ? 2.8F : 1.6F) * (0.45F + 0.90F * relief);
        const float pad = isPaddle ? 6.0F : 3.0F;
        const float a = (isPaddle ? brickShadowAlpha * 1.18F : brickShadowAlpha) * b.appear;
        pushFx(
            b.x + offX, b.y + offY,
            b.width * 0.5F * b.appear + pad,
            b.height * 0.5F * b.appear + pad,
            b.rotation, 0.0F, a, 1.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }

    for (const auto& ball : scene.balls) {
        const float sRad = ball.radius * 1.48F;
        pushFx(
            ball.x + ball.radius * (0.30F + 0.28F * relief),
            ball.y + ball.radius * (0.42F + 0.40F * relief),
            sRad, sRad, 0.0F, 0.0F,
            ballShadowAlpha, 0.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }

    for (const auto& tr : scene.trails) {
        if (tr.alpha <= 0.01F) continue;
        const float dx = tr.x1 - tr.x0;
        const float dy = tr.y1 - tr.y0;
        const float len = std::hypot(dx, dy);
        if (len < 0.5F) continue;
        pushFx(
            (tr.x0 + tr.x1) * 0.5F,
            (tr.y0 + tr.y1) * 0.5F,
            std::max(len * 0.62F, tr.radius * 0.55F),
            tr.radius * 0.90F,
            std::atan2(dy, dx),
            1.0F,
            tr.alpha * (scene.isDarkTheme > 0.5F ? 0.48F : 0.34F) * stageFade,
            tr.color[3] > 1.5F ? 1.0F : 0.0F,
            tr.color[0], tr.color[1], tr.color[2]
        );
    }

    if (scene.aimActive > 0.01F && scene.aimSegmentCount > 0U) {
        const auto& rayCol = scene.aimOnPowerUp > 0.5F ? scene.onTertiaryContainer : scene.onPrimaryContainer;
        const std::uint32_t segCount = std::min<std::uint32_t>(scene.aimSegmentCount, Pinball3DScene::kMaxAimSegments);
        for (std::uint32_t i = 0; i < segCount; ++i) {
            const auto& seg = scene.aimSegments[i];
            if (seg.alpha <= 0.01F) continue;
            const float dx = seg.x1 - seg.x0;
            const float dy = seg.y1 - seg.y0;
            const float len = std::hypot(dx, dy);
            if (len < 2.0F) continue;
            pushFx(
                (seg.x0 + seg.x1) * 0.5F,
                (seg.y0 + seg.y1) * 0.5F,
                len * 0.5F,
                8.5F,
                std::atan2(dy, dx),
                2.0F,
                seg.alpha * scene.aimActive * stageFade,
                scene.aimOnPowerUp,
                rayCol[0], rayCol[1], rayCol[2]
            );
        }
        pushFx(
            scene.aimHitX, scene.aimHitY,
            15.0F, 15.0F, 0.0F, 3.0F,
            0.90F * scene.aimActive * stageFade,
            scene.aimOnPowerUp,
            rayCol[0], rayCol[1], rayCol[2]
        );
    }

    if (!fxData_.empty()) {
        glUseProgram(fxProgram_);
        glUniform2f(fxResLoc_, fW, fH);
        glUniform4f(fxTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
        glUniform4f(fxBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
        glUniform4f(fxViewLoc_, persp, relief, scene.fullBleed, scaleY);
        glUniform2f(fxShakeLoc_, scene.shakeX, scene.shakeY);
        glUniform1f(fxTimeLoc_, scene.time);
        glUniform1f(fxIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(fxVao_);
        uploadBuffer(fxInstanceVbo_, fxCapacity_, fxData_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(fxData_.size() / 12));
    }

    // ─── Pass 3A: 单 Pass 光学琉璃晶块 + 道具宝石 + 挡板 ───
    if (!scene.bricks.empty()) {
        brickData_.clear();
        brickData_.reserve(scene.bricks.size() * 16U);
        for (const auto& b : scene.bricks) {
            if (b.appear <= 0.01F) continue;
            const bool isPaddle = b.kind > 5.5F && b.kind < 6.5F;
            const float scale = b.appear * (1.0F + b.hitFlash * (isPaddle ? 0.03F : 0.08F));
            brickData_.insert(brickData_.end(), {
                b.x, b.y, b.width * scale, b.height * scale,
                b.rotation, b.kind, b.crackLevel, b.hitFlash,
                b.color[0], b.color[1], b.color[2], b.color[3] * b.appear,
                b.accentColor[0], b.accentColor[1], b.accentColor[2], b.accentColor[3],
            });
        }

        if (!brickData_.empty()) {
            glUseProgram(brickProgram_);
            glUniform2f(brickResLoc_, fW, fH);
            glUniform4f(brickTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
            glUniform4f(brickBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
            glUniform4f(brickViewLoc_, persp, relief, scene.fullBleed, scaleY);
            glUniform2f(brickShakeLoc_, scene.shakeX, scene.shakeY);
            glUniform1f(brickTimeLoc_, scene.time);
            glUniform1f(brickIsDarkLoc_, scene.isDarkTheme);
            glUniform1f(brickOverlayDimLoc_, scene.overlayDim);
            glUniform4fv(brickSurfaceLoc_, 1, scene.surfaceColor.data());
            glUniform4fv(brickPrimaryLoc_, 1, scene.primaryContainer.data());
            glUniform4fv(brickErrorInkLoc_, 1, scene.errorInk.data());
            glUniform1i(brickNoiseTexLoc_, 0);
            glBindVertexArray(brickVao_);
            uploadBuffer(brickInstanceVbo_, brickCapacity_, brickData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(brickData_.size() / 16));
        }
    }

    // ─── Pass 3B: 解析折射琉璃球体 ───
    if (!scene.balls.empty()) {
        orbData_.clear();
        orbData_.reserve(scene.balls.size() * 16U);
        for (const auto& ball : scene.balls) {
            const float qScale = ball.enlargeRatio > 0.01F
                ? 1.90F
                : (ball.pierceRatio > 0.01F ? 1.62F : 1.32F);
            orbData_.insert(orbData_.end(), {
                ball.x, ball.y, ball.radius, qScale,
                ball.vx, ball.vy, ball.enlargeRatio, ball.flash,
                ball.color[0], ball.color[1], ball.color[2], ball.color[3],
                ball.accentColor[0], ball.accentColor[1], ball.accentColor[2], ball.pierceRatio,
            });
        }
        glUseProgram(orbProgram_);
        glUniform2f(orbResLoc_, fW, fH);
        glUniform4f(orbTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
        glUniform4f(orbBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
        glUniform4f(orbViewLoc_, persp, relief, scene.balls.size() > 24U ? 1.0F : 0.0F, scaleY);
        glUniform2f(orbShakeLoc_, scene.shakeX, scene.shakeY);
        glUniform1f(orbTimeLoc_, scene.time);
        glUniform1f(orbIsDarkLoc_, scene.isDarkTheme);
        glUniform1f(orbOverlayDimLoc_, scene.overlayDim);
        glUniform4fv(orbPrimaryLoc_, 1, scene.primaryContainer.data());
        glUniform4fv(orbTertiaryLoc_, 1, scene.tertiaryContainer.data());
        glUniform4fv(orbSurfaceLoc_, 1, scene.surfaceColor.data());
        glBindVertexArray(orbVao_);
        uploadBuffer(orbInstanceVbo_, orbCapacity_, orbData_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(orbData_.size() / 16));
    }

    // ─── Pass 3C: 十字棱光束高能射线（绘于砖块与弹球之上，视觉贯穿力拉满）───
    if (scene.laserCount > 0U) {
        fxData_.clear();
        const std::uint32_t count = std::min<std::uint32_t>(scene.laserCount, Pinball3DScene::kMaxLasers);
        for (std::uint32_t i = 0; i < count; ++i) {
            const auto& beam = scene.lasers[i];
            if (beam.ageSeconds < 0.0F || beam.ageSeconds >= beam.durationSeconds) continue;
            const float progress = beam.ageSeconds / std::max(beam.durationSeconds, 0.01F);
            const float fade = (1.0F - progress) * (1.0F - progress);
            const float dx = beam.x1 - beam.x0;
            const float dy = beam.y1 - beam.y0;
            const float len = std::hypot(dx, dy);
            if (len < 2.0F) continue;
            const float beamHalfW = (18.0F - progress * 8.0F);
            pushFx(
                (beam.x0 + beam.x1) * 0.5F,
                (beam.y0 + beam.y1) * 0.5F,
                len * 0.5F,
                beamHalfW,
                std::atan2(dy, dx),
                4.0F,
                fade * stageFade,
                0.0F,
                beam.color[0], beam.color[1], beam.color[2]
            );
        }
        if (!fxData_.empty()) {
            glUseProgram(fxProgram_);
            glUniform2f(fxResLoc_, fW, fH);
            glUniform4f(fxTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
            glUniform4f(fxBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
            glUniform4f(fxViewLoc_, persp, relief, scene.fullBleed, scaleY);
            glUniform2f(fxShakeLoc_, scene.shakeX, scene.shakeY);
            glUniform1f(fxTimeLoc_, scene.time);
            glUniform1f(fxIsDarkLoc_, scene.isDarkTheme);
            glBindVertexArray(fxVao_);
            uploadBuffer(fxInstanceVbo_, fxCapacity_, fxData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(fxData_.size() / 12));
        }
    }

    // ─── Pass 4: 切面玻璃碎屑 & 光学星芒微粒 ───
    if (!scene.particles.empty()) {
        particleData_.clear();
        particleData_.reserve(scene.particles.size() * 9U);
        for (const auto& pt : scene.particles) {
            if (pt.alpha <= 0.005F) continue;
            particleData_.insert(particleData_.end(), {
                pt.x, pt.y, pt.size, pt.rotation,
                pt.r, pt.g, pt.b, pt.alpha * stageFade,
                pt.kind,
            });
        }
        if (!particleData_.empty()) {
            glUseProgram(particleProgram_);
            glUniform2f(partResLoc_, fW, fH);
            glUniform4f(partTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
            glUniform4f(partBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
            glUniform4f(partViewLoc_, persp, relief, scene.fullBleed, scaleY);
            glUniform2f(partShakeLoc_, scene.shakeX, scene.shakeY);
            glUniform1f(partTimeLoc_, scene.time);
            glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
            glBindVertexArray(particleVao_);
            uploadBuffer(particleInstanceVbo_, particleCapacity_, particleData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(particleData_.size() / 9));
        }
    }

    glBindVertexArray(0);
}

void GlPinball3DRenderer::destroy() {
    if (noiseTexture_) glDeleteTextures(1, &noiseTexture_);
    if (stageProgram_) glDeleteProgram(stageProgram_);
    if (fxProgram_) glDeleteProgram(fxProgram_);
    if (brickProgram_) glDeleteProgram(brickProgram_);
    if (orbProgram_) glDeleteProgram(orbProgram_);
    if (particleProgram_) glDeleteProgram(particleProgram_);
    if (emptyVao_) glDeleteVertexArrays(1, &emptyVao_);
    if (quadVbo_) glDeleteBuffers(1, &quadVbo_);
    if (fxVao_) glDeleteVertexArrays(1, &fxVao_);
    if (fxInstanceVbo_) glDeleteBuffers(1, &fxInstanceVbo_);
    if (brickVao_) glDeleteVertexArrays(1, &brickVao_);
    if (brickInstanceVbo_) glDeleteBuffers(1, &brickInstanceVbo_);
    if (orbVao_) glDeleteVertexArrays(1, &orbVao_);
    if (orbInstanceVbo_) glDeleteBuffers(1, &orbInstanceVbo_);
    if (particleVao_) glDeleteVertexArrays(1, &particleVao_);
    if (particleInstanceVbo_) glDeleteBuffers(1, &particleInstanceVbo_);
    noiseTexture_ = 0;
    stageProgram_ = fxProgram_ = brickProgram_ = orbProgram_ = particleProgram_ = 0;
    emptyVao_ = quadVbo_ = fxVao_ = fxInstanceVbo_ = brickVao_ = brickInstanceVbo_ = 0;
    orbVao_ = orbInstanceVbo_ = particleVao_ = particleInstanceVbo_ = 0;
    fxCapacity_ = brickCapacity_ = orbCapacity_ = particleCapacity_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
