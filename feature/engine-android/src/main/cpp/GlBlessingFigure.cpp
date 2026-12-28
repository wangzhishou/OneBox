#include "GlBlessingFigure.hpp"
#include "BlessingFigures.hpp"
#include "BlessingFigureShader.hpp"
#include "BlessingProgram.hpp"

#include <cstddef>

namespace onebox::android {
using namespace blessing;

void GlBlessingFigure::upload(int id) {
    Mesh m;
    // 当前最大模型含特效约 54k 顶点，切换时一次分配。
    m.vertices.reserve(55000);
    m.indices.reserve(320000);
    if (id == Blessing3DScene::kGuanyin)
        guanyin(m);
    else if (id == Blessing3DScene::kCupid)
        cupid(m);
    else
        angel(m);
    offsets_[1] = m.indices.size();
    m.joint = Body;
    if (id == Blessing3DScene::kGuanyin)
        dew(m);
    else if (id == Blessing3DScene::kCupid)
        arrowBurst(m);
    else
        feather(m);
    offsets_[2] = m.indices.size();
    if (id == Blessing3DScene::kGuanyin)
        m.arc(0xff789b, {0, -8, 0}, {3, -3, 0}, {2, 3, 0}, {0, 8, 1}, 4.2f, 0, 0, .44f, Satin, 9);
    else if (id == Blessing3DScene::kCupid)
        heart(m, rose, {}, 6);
    else
        m.ring(gold, {}, 5, 5, .94f, 1.26f, 0, 18);
    offsets_[3] = m.indices.size();
    star(m);
    offsets_[4] = m.indices.size();
    glBindBuffer(GL_ARRAY_BUFFER, vbo_);
    glBufferData(GL_ARRAY_BUFFER, m.vertices.size() * sizeof(Vertex), m.vertices.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo_);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, m.indices.size() * sizeof(uint32_t), m.indices.data(),
                 GL_STATIC_DRAW);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, sizeof(Vertex), nullptr);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, sizeof(Vertex), (void*)offsetof(Vertex, normal));
    glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, GL_TRUE, sizeof(Vertex), (void*)offsetof(Vertex, red));
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, sizeof(Vertex), (void*)offsetof(Vertex, joint));
    for (int i = 0; i < 4; ++i) glEnableVertexAttribArray(i);
    glBindBuffer(GL_ARRAY_BUFFER, 0);
    id_ = id;
}

void GlBlessingFigure::resize(int width, int height) {
    if (width == width_ && height == height_) return;
    auto attach = [](GLuint texture, int w, int h, GLenum format, GLenum channels) {
        bool depth = format == GL_DEPTH_COMPONENT16;
        glBindTexture(GL_TEXTURE_2D, texture);
        glTexImage2D(GL_TEXTURE_2D, 0, format, w, h, 0, channels, depth ? GL_UNSIGNED_SHORT : GL_UNSIGNED_BYTE,
                     nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, depth ? GL_NEAREST : GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, depth ? GL_NEAREST : GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glFramebufferTexture2D(GL_FRAMEBUFFER, depth ? GL_DEPTH_ATTACHMENT : GL_COLOR_ATTACHMENT0,
                               GL_TEXTURE_2D, texture, 0);
    };
    glBindFramebuffer(GL_FRAMEBUFFER, maskFbo_);
    attach(mask_, (width + 1) / 2, (height + 1) / 2, GL_R8, GL_RED);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo_);
    attach(paint_, width, height, GL_RGBA8, GL_RGBA);
    attach(depth_, width, height, GL_DEPTH_COMPONENT16, GL_DEPTH_COMPONENT);
    glBindTexture(GL_TEXTURE_2D, 0);
    width_ = width;
    height_ = height;
}

void GlBlessingFigure::draw(const Blessing3DScene& scene, GLuint target, int width, int height,
                            GLuint emptyVao) {
    if (!vao_) initialize();
    if (!program_ || !finish_ || !occlusion_) return;
    glBindVertexArray(vao_);
    if (id_ != scene.artifactId) upload(scene.artifactId);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo_);
    glActiveTexture(GL_TEXTURE0);
    resize(width, height);
    glEnable(GL_DEPTH_TEST);
    glDepthMask(GL_TRUE);
    glDepthFunc(GL_LESS);
    // 后处理使用预乘透明度判断覆盖范围，不能沿用舞台的清屏颜色。
    constexpr GLfloat transparent[4]{};
    glClearBufferfv(GL_COLOR, 0, transparent);
    glClear(GL_DEPTH_BUFFER_BIT);
    glUseProgram(program_);
    float scale = std::min(float(width), .54f * height) / (id_ == Blessing3DScene::kAngel ? 246.f : 232.f);
    float stage[] = {scene.heroCenterX, scene.heroCenterY, scale / width, scale / height};
    glUniform4fv(stage_, 1, stage);
    const bool live = scene.staticMode < .5f;
    glUniform4f(pose_, scene.yawRad, scene.pitchRad, live ? scene.tapProgress : 0, live ? scene.time : 0);
    glUniform4f(action_, id_, live ? scene.chargeLevel : 0, 0, 0);
    glDrawElements(GL_TRIANGLES, offsets_[1], GL_UNSIGNED_INT, nullptr);
    const float glow = live ? drawBursts(scene) : 0;
    finishFrame(target, emptyVao, stage, scene.accentColor.data(), glow);
}

void GlBlessingFigure::initialize() {
    program_ = linkProgram({figureVert}, {figureFrag});
    occlusion_ = linkProgram({kFullscreenVert}, {occlusionFrag});
    finish_ = linkProgram({kFullscreenVert}, {finishFrag});
    glGenVertexArrays(1, &vao_);
    glGenBuffers(1, &vbo_);
    glGenBuffers(1, &ibo_);
    glGenFramebuffers(1, &fbo_);
    glGenTextures(1, &paint_);
    glGenTextures(1, &depth_);
    glGenFramebuffers(1, &maskFbo_);
    glGenTextures(1, &mask_);
    if (!program_ || !finish_ || !occlusion_) return;
    maskScale_ = glGetUniformLocation(occlusion_, "scale");
    stage_ = glGetUniformLocation(program_, "stage");
    pose_ = glGetUniformLocation(program_, "pose");
    action_ = glGetUniformLocation(program_, "action");
    burst_ = glGetUniformLocation(program_, "burst");
    finishStage_ = glGetUniformLocation(finish_, "stage");
    aura_ = glGetUniformLocation(finish_, "aura");
    glUseProgram(finish_);
    glUniform1i(glGetUniformLocation(finish_, "mask"), 1);
}

void GlBlessingFigure::finishFrame(GLuint target, GLuint emptyVao, const float* stage, const float* tint,
                                   float glow) {
    glDisable(GL_DEPTH_TEST);
    glBindVertexArray(emptyVao);
    // 半分辨率估计接触阴影。合成时以线性过滤重建柔和的半影。
    glBindFramebuffer(GL_FRAMEBUFFER, maskFbo_);
    glViewport(0, 0, (width_ + 1) / 2, (height_ + 1) / 2);
    glUseProgram(occlusion_);
    glUniform2f(maskScale_, stage[2], stage[3]);
    glBindTexture(GL_TEXTURE_2D, depth_);
    glDrawArrays(GL_TRIANGLES, 0, 3);
    glBindFramebuffer(GL_FRAMEBUFFER, target);
    glViewport(0, 0, width_, height_);
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glUseProgram(finish_);
    glUniform4fv(finishStage_, 1, stage);
    glUniform4f(aura_, tint[0], tint[1], tint[2], glow);
    glBindTexture(GL_TEXTURE_2D, paint_);
    glActiveTexture(GL_TEXTURE1);
    glBindTexture(GL_TEXTURE_2D, mask_);
    glDrawArrays(GL_TRIANGLES, 0, 3);
    glBindTexture(GL_TEXTURE_2D, 0);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, 0);
}

float GlBlessingFigure::drawBursts(const Blessing3DScene& scene) {
    float glow = scene.chargeLevel;
    for (size_t i = 0; i < scene.ripples.size(); ++i) {
        const auto& r = scene.ripples[i];
        if (r[2] < 0 || r[3] <= 0) continue;
        glow = std::max(glow, std::min(1.f, r[3] * .69f) * std::min(1.f - r[2] * .81f, r[2] * 5.f));
        if (r[2] < .18f) continue;
        glUniform4fv(burst_, 1, r.data());
        const bool charged = r[3] > 1.35f;
        // 按上传顺序分别绘制主体抛射物、伴随物和闪星；四个触发槽共用同一份顶点数据。
        const int counts[] = {0, id_ == Blessing3DScene::kCupid ? 12 : 36, 32, 48};
        for (int batch = 1; batch <= 3; ++batch) {
            glUniform4f(action_, id_, 0, batch, i);
            glDrawElementsInstanced(GL_TRIANGLES, offsets_[batch + 1] - offsets_[batch], GL_UNSIGNED_INT,
                                    reinterpret_cast<void*>(offsets_[batch] * sizeof(uint32_t)),
                                    counts[batch] * (charged ? 2 : 1));
        }
    }
    return glow;
}

void GlBlessingFigure::destroy() {
    if (!vao_) return;
    glDeleteProgram(program_);
    glDeleteProgram(finish_);
    glDeleteProgram(occlusion_);
    glDeleteTextures(1, &mask_);
    glDeleteFramebuffers(1, &maskFbo_);
    glDeleteVertexArrays(1, &vao_);
    glDeleteBuffers(1, &vbo_);
    glDeleteBuffers(1, &ibo_);
    glDeleteFramebuffers(1, &fbo_);
    glDeleteTextures(1, &paint_);
    glDeleteTextures(1, &depth_);
    *this = {};
}
}  // namespace onebox::android
