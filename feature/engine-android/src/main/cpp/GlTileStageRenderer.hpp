#pragma once

#include <GLES3/gl3.h>

#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlTileStageRenderer final {
public:
    ~GlTileStageRenderer();

    void draw(const TileStage3DScene& scene, GLuint targetFbo, int width, int height);
    void destroy();

private:
    bool ensureResources();
    void cacheUniforms();
    void buildTrayGeometry();
    void buildTileGeometry();
    void buildParticleGeometry();
    void ensureAtlasTexture(const TileStage3DScene& scene);

    struct TrayUniforms {
        GLint viewProj = -1;
        GLint boardModel = -1;
        GLint trayHalf = -1;
        GLint halfSize = -1;
        GLint trayRadius = -1;
        GLint gridCount = -1;
        GLint trayStyle = -1;
        GLint time = -1;
        GLint isDark = -1;
        GLint isGlass = -1;
        GLint camPos = -1;
        GLint trayColor = -1;
        GLint trayBorderColor = -1;
        GLint slotColor = -1;
        GLint gridLineColor = -1;
        GLint accentColor = -1;
        GLint ripples = -1;
        GLint rippleColors = -1;
    } trayU_;

    struct SideUniforms {
        GLint viewProj = -1;
        GLint boardModel = -1;
        GLint trayHalf = -1;
        GLint trayRadius = -1;
        GLint thickness = -1;
        GLint trayColor = -1;
        GLint trayBorderColor = -1;
        GLint isGlass = -1;
        GLint isDark = -1;
        GLint camPos = -1;
    } sideU_;

    struct ShadowUniforms {
        GLint viewProj = -1;
        GLint boardModel = -1;
        GLint halfSize = -1;
        GLint strength = -1;
    } shadowU_;

    struct TileUniforms {
        GLint viewProj = -1;
        GLint boardModel = -1;
        GLint halfSize = -1;
        GLint camPos = -1;
        GLint isDark = -1;
        GLint hasAtlas = -1;
        GLint atlasGrid = -1;
        GLint atlas = -1;
    } tileU_;

    struct ParticleUniforms {
        GLint viewProj = -1;
        GLint boardModel = -1;
        GLint viewportHeight = -1;
    } particleU_;

    bool initialized_ = false;
    GLuint trayProgram_ = 0;
    GLuint sideProgram_ = 0;
    GLuint shadowProgram_ = 0;
    GLuint tileProgram_ = 0;
    GLuint particleProgram_ = 0;

    GLuint trayVao_ = 0;
    GLuint trayVbo_ = 0;
    GLuint sideVao_ = 0;
    GLuint sideVbo_ = 0;
    GLsizei sideVertexCount_ = 0;

    GLuint tileVao_ = 0;
    GLuint tileVbo_ = 0;
    GLuint tileIbo_ = 0;
    GLsizei tileIndexCount_ = 0;
    GLuint instanceVbo_ = 0;
    std::size_t instanceCapacity_ = 0;

    GLuint shadowVao_ = 0;
    GLuint shadowQuadVbo_ = 0;

    GLuint particleVao_ = 0;
    GLuint particleVbo_ = 0;
    std::size_t particleCapacity_ = 0;

    GLuint atlasTex_ = 0;
    std::uint64_t uploadedAtlasRev_ = 0;
    int atlasWidth_ = 0;
    int atlasHeight_ = 0;

    std::vector<float> instanceScratch_;
    std::vector<float> particleScratch_;
};

}  // namespace onebox::android
