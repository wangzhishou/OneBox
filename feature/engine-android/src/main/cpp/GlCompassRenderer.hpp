#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 3D 指南针 & 传统风水罗盘 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 仅在 Compass3DScene 激活时初始化着色器、几何缓冲与高分贴图，对其他引擎页零开销。
 * 管线顺序：
 *   1. 透明清深度
 *   2. 3D 实体 PBR/金属/漆木/贴图 Mesh（固定外壳 + 旋转表盘 + 3D 立体磁针）
 *   3. 半透明蓝宝石拱形玻璃罩 + 3D 水平水准气泡（Fresnel 反光 + 倾角高光）
 */
class GlCompassRenderer {
public:
    ~GlCompassRenderer();

    void draw(const Compass3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    struct MeshBuffers {
        GLuint vao = 0;
        GLuint vbo = 0;
        GLuint ibo = 0;
        std::uint64_t revision = 0;
        GLsizei indexCount = 0;
    };

    bool ensureInitialized();
    void setupMeshAttributes(MeshBuffers& mesh);
    void uploadMesh(
        MeshBuffers& mesh,
        std::uint64_t revision,
        const std::vector<CompassVertex3D>& vertices,
        const std::vector<std::uint32_t>& indices
    );
    void destroyMesh(MeshBuffers& mesh);
    void uploadTextureIfNeeded(
        GLuint& texId,
        std::uint64_t& uploadedRev,
        std::uint64_t sceneRev,
        int width,
        int height,
        const std::vector<std::uint8_t>& rgba
    );
    void buildGlassDomeMesh();

    bool initialized_ = false;
    bool ready_ = false;

    GLuint meshProgram_ = 0;
    GLuint glassProgram_ = 0;

    MeshBuffers housingMesh_{};
    MeshBuffers dialMesh_{};
    MeshBuffers needleMesh_{};

    GLuint glassVao_ = 0;
    GLuint glassVbo_ = 0;
    GLuint glassIbo_ = 0;
    GLsizei glassIndexCount_ = 0;

    GLuint luopanTex_ = 0;
    std::uint64_t uploadedLuopanTexRev_ = 0;
    GLuint classicTex_ = 0;
    std::uint64_t uploadedClassicTexRev_ = 0;

    // Mesh shader uniforms
    GLint meshViewProjLoc_ = -1;
    GLint meshModelLoc_ = -1;
    GLint meshCameraPosLoc_ = -1;
    GLint meshKeyLightColorLoc_ = -1;
    GLint meshRimLightColorLoc_ = -1;
    GLint meshAmbientTintLoc_ = -1;
    GLint meshTiltLoc_ = -1;
    GLint meshIsDarkLoc_ = -1;
    GLint meshModeLoc_ = -1;
    GLint meshNeedleAngleLoc_ = -1;
    GLint meshHasTexLoc_ = -1;
    GLint meshDialTexLoc_ = -1;

    // Glass dome shader uniforms
    GLint glassViewProjLoc_ = -1;
    GLint glassModelLoc_ = -1;
    GLint glassCameraPosLoc_ = -1;
    GLint glassKeyLightColorLoc_ = -1;
    GLint glassRimLightColorLoc_ = -1;
    GLint glassAccentColorLoc_ = -1;
    GLint glassTiltLoc_ = -1;
    GLint glassIsDarkLoc_ = -1;
    GLint glassOpacityLoc_ = -1;
    GLint glassShowBubbleLoc_ = -1;
    GLint glassBubbleOffsetLoc_ = -1;
    GLint glassIsLevelLoc_ = -1;
};

}  // namespace onebox::android
