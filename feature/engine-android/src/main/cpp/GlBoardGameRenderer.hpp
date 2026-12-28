#pragma once

#include <GLES3/gl3.h>

#include <cstddef>
#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlBoardGameRenderer final {
public:
    ~GlBoardGameRenderer();

    void draw(const BoardGame3DScene& scene, GLuint targetFbo, int width, int height);
    void destroy();

private:
    bool ensureResources();
    void cacheUniforms();
    void buildBoardCausticMesh();
    void buildBoardSlabMesh();
    void buildPieceMesh();
    void ensureAtlasTexture(const BoardGame3DScene& scene);

    struct BoardCausticUniforms {
        GLint viewProj = -1;
        GLint halfSize = -1;
        GLint cornerR = -1;
        GLint depthFactor = -1;
        GLint tiltRad = -1;
        GLint isDark = -1;
        GLint isGlass = -1;
        GLint gameKind = -1;
        GLint themePrimary = -1;
        GLint surfacePrimary = -1;
        GLint surfaceSecondary = -1;
    } causticU_;

    struct BoardUniforms {
        GLint viewProj = -1;
        GLint halfSize = -1;
        GLint cornerR = -1;
        GLint camPos = -1;
        GLint depthFactor = -1;
        GLint tiltRad = -1;
        GLint passMode = -1;
        GLint gameKind = -1;
        GLint cols = -1;
        GLint rows = -1;
        GLint flipped = -1;
        GLint time = -1;
        GLint isDark = -1;
        GLint woodStrength = -1;
        GLint isGlass = -1;
        GLint surfacePrimary = -1;
        GLint surfaceSecondary = -1;
        GLint frameOuter = -1;
        GLint frameInnerBevel = -1;
        GLint gridLine = -1;
        GLint lastMoveAccent = -1;
        GLint selectionAccent = -1;
        GLint checkAccent = -1;
        GLint themePrimary = -1;
        GLint themeSurface = -1;
        GLint themeOnSurface = -1;
        GLint ripples = -1;
        GLint winLine = -1;
        GLint winActive = -1;
        GLint hasAtlas = -1;
        GLint atlasGrid = -1;
        GLint atlas = -1;
    } boardU_;

    struct ShadowUniforms {
        GLint viewProj = -1;
        GLint halfSize = -1;
        GLint depthFactor = -1;
        GLint isDark = -1;
        GLint isGlass = -1;
        GLint gameKind = -1;
        GLint themePrimary = -1;
        GLint redInk = -1;
    } shadowU_;

    struct PieceUniforms {
        GLint viewProj = -1;
        GLint halfSize = -1;
        GLint depthFactor = -1;
        GLint tiltRad = -1;
        GLint passMode = -1;
        GLint gameKind = -1;
        GLint isDark = -1;
        GLint isGlass = -1;
        GLint camPos = -1;
        GLint pieceLight = -1;
        GLint pieceLightEdge = -1;
        GLint pieceDark = -1;
        GLint pieceDarkEdge = -1;
        GLint redInk = -1;
        GLint blackInk = -1;
        GLint selectionAccent = -1;
        GLint themePrimary = -1;
        GLint themeSurface = -1;
        GLint themeOnSurface = -1;
        GLint hasAtlas = -1;
        GLint atlasGrid = -1;
        GLint atlas = -1;
    } pieceU_;

    bool initialized_ = false;
    GLuint causticProgram_ = 0;
    GLuint boardProgram_ = 0;
    GLuint shadowProgram_ = 0;
    GLuint pieceProgram_ = 0;

    GLuint causticVao_ = 0;
    GLuint causticVbo_ = 0;

    GLuint boardVao_ = 0;
    GLuint boardVbo_ = 0;
    GLsizei boardVertexCount_ = 0;

    GLuint pieceVao_ = 0;
    GLuint pieceVbo_ = 0;
    GLuint pieceIbo_ = 0;
    GLsizei pieceIndexCount_ = 0;
    GLuint instanceVbo_ = 0;
    std::size_t instanceCapacity_ = 0;

    GLuint shadowVao_ = 0;
    GLuint shadowQuadVbo_ = 0;

    GLuint atlasTex_ = 0;
    std::uint64_t uploadedAtlasRev_ = 0;
    int atlasWidth_ = 0;
    int atlasHeight_ = 0;

    std::vector<float> instanceScratch_;
    std::vector<std::size_t> sortOrder_;
};

}  // namespace onebox::android
