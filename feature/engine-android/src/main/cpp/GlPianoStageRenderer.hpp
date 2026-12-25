#pragma once

#include <GLES3/gl3.h>

#include "onebox/core/Components.hpp"

namespace onebox::android {

/**
 * 电子琴 3D 程序化声学共鸣舞台渲染器（OpenGL ES 3.0，懒加载）
 *
 * 零外部贴图、零外部网格文件，纯 GLSL 物理微距光影渲染 4 种音色发声腔体：
 *   0 = Grand     : 俯倾 3D 镀金/主题金属琴弦竖琴架 + 驻波振颤 + 曲桥高光与投影
 *   1 = Electric  : Rhodes 弹性金属音叉簧片 + 拾音磁柱阵列 + 电感微晕
 *   2 = Music Box : 自转精密微凸点金属音筒 + 渐长金属梳齿弹拨星芒
 *   3 = Pad       : 3D 声学谐波流体丝带曲面（直连实时 PCM 波形与和弦能量）
 */
class GlPianoStageRenderer {
public:
    ~GlPianoStageRenderer();

    void draw(const Piano3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint program_ = 0;

    GLint resolutionLoc_ = -1;
    GLint timeLoc_ = -1;
    GLint isDarkLoc_ = -1;
    GLint timbreLoc_ = -1;
    GLint prevTimbreLoc_ = -1;
    GLint morphLoc_ = -1;
    GLint sustainLoc_ = -1;
    GLint reverbLoc_ = -1;
    GLint peakLoc_ = -1;
    GLint stageBottomLoc_ = -1;
    GLint visibleSemitonesLoc_ = -1;
    GLint primaryLoc_ = -1;
    GLint secondaryLoc_ = -1;
    GLint tertiaryLoc_ = -1;
    GLint surfaceLoc_ = -1;
    GLint onSurfaceLoc_ = -1;
    GLint slotEnergyLoc_ = -1;
    GLint slotStrikeLoc_ = -1;
    GLint waveformLoc_ = -1;
};

}  // namespace onebox::android
