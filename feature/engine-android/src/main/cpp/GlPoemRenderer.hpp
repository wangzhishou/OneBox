#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlPoemRenderer {
public:
    void draw(const Poem3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void ensureInternalTarget(int targetW, int targetH);
    void syncTextures(const Poem3DScene& scene);

    bool initialized_ = false;
    bool ready_ = false;

    GLuint emptyVao_ = 0;
    GLuint backdropProgram_ = 0;
    GLuint particleProgram_ = 0;

    // Clamped-resolution offscreen target (~1.2M pixels cap) for silky ink wash & low GPU load
    GLuint inkFbo_ = 0;
    GLuint inkTex_ = 0;
    int inkWidth_ = 0;
    int inkHeight_ = 0;

    // Optional uploaded R8 micro textures (Xuan paper + 2x2 sumi-e sprite atlas)
    GLuint xuanTex_ = 0;
    std::uint64_t xuanRevision_ = 0;
    bool hasXuanTex_ = false;

    GLuint inkAtlasTex_ = 0;
    std::uint64_t inkAtlasRevision_ = 0;
    bool hasInkAtlas_ = false;

    // Backdrop uniforms
    GLint bdResolutionLoc_ = -1;
    GLint bdTimeLoc_ = -1;
    GLint bdMoodLoc_ = -1;
    GLint bdPrevMoodLoc_ = -1;
    GLint bdMoodBlendLoc_ = -1;
    GLint bdPagerOffsetLoc_ = -1;
    GLint bdScrollLoc_ = -1;
    GLint bdTiltLoc_ = -1;
    GLint bdHeroCenterLoc_ = -1;
    GLint bdHeroRadiusLoc_ = -1;
    GLint bdRecitePulseLoc_ = -1;
    GLint bdIsDarkLoc_ = -1;
    GLint bdPrimaryLoc_ = -1;
    GLint bdSecondaryLoc_ = -1;
    GLint bdTertiaryLoc_ = -1;
    GLint bdSurfaceLoc_ = -1;
    GLint bdOnSurfaceLoc_ = -1;
    GLint bdRipplesLoc_ = -1;
    GLint bdHasXuanLoc_ = -1;
    GLint bdHasAtlasLoc_ = -1;
    GLint bdXuanTexLoc_ = -1;
    GLint bdAtlasTexLoc_ = -1;

    // Particle uniforms
    GLint ptResolutionLoc_ = -1;
    GLint ptIsDarkLoc_ = -1;
    GLint ptMoodLoc_ = -1;
    GLint ptPrimaryLoc_ = -1;
    GLint ptSecondaryLoc_ = -1;
    GLint ptTertiaryLoc_ = -1;
    GLint ptOnSurfaceLoc_ = -1;
    GLint ptHeroCenterLoc_ = -1;
    GLint ptHeroRadiusLoc_ = -1;
    GLint ptHasAtlasLoc_ = -1;
    GLint ptAtlasTexLoc_ = -1;
    GLint ptDataALoc_ = -1; // vec4[48]: x, y, depth, size
    GLint ptDataBLoc_ = -1; // vec4[48]: rotation, alpha, spriteIndex, tintMix
};

}  // namespace onebox::android
