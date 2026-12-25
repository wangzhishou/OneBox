#pragma once

#include <GLES3/gl3.h>
#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlBrowserStageRenderer {
public:
    ~GlBrowserStageRenderer();

    void draw(const BrowserStage3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    bool ensureInitialized();
    void syncTextures(const BrowserStage3DScene& scene);
    void uploadR8Texture(GLuint& tex, int w, int h, const std::uint8_t* data, bool repeat);
    void uploadRgbaTexture(GLuint& tex, int w, int h, const std::uint8_t* data);

    bool initialized_ = false;
    GLuint emptyVao_ = 0;
    GLuint quadVao_ = 0;
    GLuint quadVbo_ = 0;

    // Pass 1: Fullscreen optical caustic ambient stage
    GLuint ambientProgram_ = 0;
    GLint ambResLoc_ = -1;
    GLint ambTimeLoc_ = -1;
    GLint ambModeLoc_ = -1;
    GLint ambIsDarkLoc_ = -1;
    GLint ambIsGlassLoc_ = -1;
    GLint ambPrivacyLoc_ = -1;
    GLint ambTimeOfDayLoc_ = -1;
    GLint ambFocusPulseLoc_ = -1;
    GLint ambTiltLoc_ = -1;
    GLint ambPrimaryLoc_ = -1;
    GLint ambSecondaryLoc_ = -1;
    GLint ambTertiaryLoc_ = -1;
    GLint ambSurfaceLoc_ = -1;
    GLint ambRipplesLoc_ = -1;
    GLint ambHasGrainLoc_ = -1;
    GLint ambHasCausticLoc_ = -1;
    GLint ambGrainTexLoc_ = -1;
    GLint ambCausticTexLoc_ = -1;

    // Pass 2: 3D spatial glass tab cards
    GLuint cardProgram_ = 0;
    GLint cardViewProjLoc_ = -1;
    GLint cardModelLoc_ = -1;
    GLint cardCardSizeLoc_ = -1;
    GLint cardAlphaLoc_ = -1;
    GLint cardGlowLoc_ = -1;
    GLint cardThumbSlotLoc_ = -1;
    GLint cardAtlasGridLoc_ = -1;
    GLint cardHasAtlasLoc_ = -1;
    GLint cardIsDarkLoc_ = -1;
    GLint cardAccentLoc_ = -1;
    GLint cardSurfaceLoc_ = -1;
    GLint cardTiltLoc_ = -1;
    GLint cardAtlasTexLoc_ = -1;
    GLint cardGrainTexLoc_ = -1;
    GLint cardHasGrainLoc_ = -1;

    // Pass 3: Luminous glass motes
    GLuint moteProgram_ = 0;
    GLuint moteVao_ = 0;
    GLuint moteVbo_ = 0;
    GLint moteAspectLoc_ = -1;

    GLuint grainTex_ = 0;
    GLuint causticTex_ = 0;
    GLuint thumbAtlasTex_ = 0;
    std::uint64_t uploadedGrainRev_ = 0;
    std::uint64_t uploadedCausticRev_ = 0;
    std::uint64_t uploadedThumbRev_ = 0;
};

}  // namespace onebox::android
