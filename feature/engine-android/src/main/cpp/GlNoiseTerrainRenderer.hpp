#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlNoiseTerrainRenderer {
public:
    void draw(const NoiseTerrain3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    struct TerrainUniforms {
        GLint viewProj = -1;
        GLint camPos = -1;
        GLint camDist = -1;
        GLint isDark = -1;
        GLint primary = -1;
        GLint secondary = -1;
        GLint tertiary = -1;
        GLint surface = -1;
        GLint onSurface = -1;
    };

    struct GroundUniforms {
        GLint viewProj = -1;
        GLint groundY = -1;
        GLint isDark = -1;
        GLint primary = -1;
        GLint surface = -1;
        GLint onSurface = -1;
    };

    struct MoteUniforms {
        GLint viewProj = -1;
        GLint pointScale = -1;
        GLint isDark = -1;
        GLint primary = -1;
        GLint tertiary = -1;
    };

    bool ensureInitialized();
    void cleanupPrograms();
    void uploadTerrainGeometry(const NoiseTerrain3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint terrainProgram_ = 0;
    GLuint groundProgram_ = 0;
    GLuint moteProgram_ = 0;

    GLuint terrainVao_ = 0;
    GLuint terrainVbo_ = 0;
    GLuint terrainIbo_ = 0;
    GLsizei terrainIndexCount_ = 0;
    GLsizeiptr terrainVboBytes_ = 0;
    std::uint64_t uploadedGeometryRevision_ = 0;

    GLuint groundVao_ = 0;

    GLuint moteVao_ = 0;
    GLuint moteVbo_ = 0;

    TerrainUniforms terrainU_{};
    GroundUniforms groundU_{};
    MoteUniforms moteU_{};
};

}  // namespace onebox::android
