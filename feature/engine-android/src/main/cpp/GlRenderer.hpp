#pragma once

#include <GLES3/gl3.h>

#include <vector>

#include "onebox/renderer/RenderGraph.hpp"

namespace onebox::android {

class GlRenderer final : public RenderBackend {
public:
    ~GlRenderer() override;

    bool initialize(int width, int height);
    void resize(int width, int height);
    void destroy();
    void clear(const Camera2D& camera) override;
    void drawSdfBatch(const std::vector<SdfInstance>& instances) override;
    void drawParticles(const std::vector<SdfInstance>& instances) override;
    void postProcess(bool bloomEnabled) override;

private:
    struct Target {
        GLuint framebuffer = 0;
        GLuint texture = 0;
        int width = 0;
        int height = 0;
    };

    Target createTarget(int width, int height);
    void destroyTarget(Target& target);
    void ensureBloomTargets();
    void drawInstances(const std::vector<SdfInstance>& instances);
    void drawFullscreen(GLuint program, GLint textureUniformLocation, GLuint texture);
    void setTarget(const Target& target);

    int width_ = 0;
    int height_ = 0;
    Target scene_;
    Target bloomA_;
    Target bloomB_;
    GLuint sdfProgram_ = 0;
    GLuint thresholdProgram_ = 0;
    GLuint blurProgram_ = 0;
    GLuint compositeProgram_ = 0;
    GLint sdfWorldSizeLoc_ = -1;
    GLint sdfCameraLoc_ = -1;
    GLint sdfShapeClipScaleLoc_ = -1;
    GLint thresholdTexLoc_ = -1;
    GLint blurTexLoc_ = -1;
    GLint blurDirLoc_ = -1;
    GLint compTexLoc_ = -1;
    GLint compBloomLoc_ = -1;
    GLint compBloomStrengthLoc_ = -1;
    GLint compExposureLoc_ = -1;
    GLuint vao_ = 0;
    GLuint emptyVao_ = 0;
    GLuint quadBuffer_ = 0;
    GLuint instanceBuffer_ = 0;
    std::size_t instanceBufferCapacity_ = 0;
    std::vector<float> instanceData_;
    Vec2 cameraOffset_{};
    float toneMappingExposure_ = 1.12F;
    float bloomStrength_ = 1.0F;
    bool alignWorldToTop_ = false;
    bool fillViewport_ = false;
};

}  // namespace onebox::android
