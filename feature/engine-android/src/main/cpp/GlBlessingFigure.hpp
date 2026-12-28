#pragma once

#include <GLES3/gl3.h>
#include "onebox/core/Components.hpp"

namespace onebox::android {

// Shared by the three articulated figures. One indexed mesh, a half-resolution occlusion mask,
// and a bounded number of instanced draws irrespective of tap frequency.
class GlBlessingFigure {
   public:
    void draw(const Blessing3DScene& scene, GLuint target, int width, int height, GLuint emptyVao);
    void destroy();

   private:
    GLuint program_ = 0, finish_ = 0, vao_ = 0, vbo_ = 0, ibo_ = 0;
    GLuint fbo_ = 0, paint_ = 0, depth_ = 0;
    GLuint occlusion_ = 0, maskFbo_ = 0, mask_ = 0;
    GLint maskScale_ = -1;
    GLint stage_ = -1, pose_ = -1, action_ = -1, burst_ = -1, finishStage_ = -1, aura_ = -1;
    int width_ = 0, height_ = 0, id_ = -1;
    GLsizei offsets_[5]{};

    void initialize();
    void upload(int id);
    float drawBursts(const Blessing3DScene& scene);
    void finishFrame(GLuint target, GLuint emptyVao, const float* stage, const float* tint, float glow);
    void resize(int width, int height);
};
}  // namespace onebox::android
