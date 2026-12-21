#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 数学函数 2D / 3D 高视觉表现 OpenGL ES 3.0 渲染器（懒加载）
 *
 * 仅在 MathPlotScene 激活时编译 Shader 与分配缓冲，对其他引擎游戏零开销。
 */
class GlMathPlotRenderer {
public:
    ~GlMathPlotRenderer();

    void draw(const MathPlotScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void uploadSurfaceMesh(const MathPlotScene& scene);
    void uploadTubeMesh(const MathPlotScene& scene);
    void uploadCurve2DMesh(const MathPlotScene& scene);
    void uploadLine3DMesh(const MathPlotScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint bg2dProgram_ = 0;
    GLuint curve2dProgram_ = 0;
    GLuint bg3dProgram_ = 0;
    GLuint grid3dProgram_ = 0;
    GLuint surfaceProgram_ = 0;
    GLuint tubeProgram_ = 0;
    GLuint line3dProgram_ = 0;

    GLuint emptyVao_ = 0;
    GLuint grid3dVao_ = 0;
    GLuint grid3dVbo_ = 0;

    GLuint surfaceVao_ = 0;
    GLuint surfaceVbo_ = 0;
    GLuint surfaceIbo_ = 0;
    std::uint64_t uploadedSurfaceRev_ = 0;
    GLsizei surfaceIndexCount_ = 0;

    GLuint tubeVao_ = 0;
    GLuint tubeVbo_ = 0;
    GLuint tubeIbo_ = 0;
    std::uint64_t uploadedTubeRev_ = 0;
    GLsizei tubeIndexCount_ = 0;

    GLuint curve2dVao_ = 0;
    GLuint curve2dVbo_ = 0;
    GLuint curve2dIbo_ = 0;
    std::uint64_t uploadedCurve2dRev_ = 0;
    GLsizei curve2dIndexCount_ = 0;

    GLuint line3dVao_ = 0;
    GLuint line3dVbo_ = 0;
    std::uint64_t uploadedLine3dRev_ = 0;
    GLsizei line3dVertexCount_ = 0;
};

}  // namespace onebox::android
