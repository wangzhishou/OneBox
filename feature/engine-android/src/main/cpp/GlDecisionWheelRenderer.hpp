#pragma once

#include <GLES3/gl3.h>

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::android {

class GlDecisionWheelRenderer {
public:
    ~GlDecisionWheelRenderer();

    void draw(const DecisionWheel3DScene& scene, GLuint sceneFramebuffer, int width, int height);
    void destroy();

private:
    struct MeshBuffer {
        GLuint vao = 0;
        GLuint vbo = 0;
        GLuint ibo = 0;
        GLsizei indexCount = 0;
    };

    bool ensureResources();
    void uploadDialTexture(const DecisionWheel3DScene& scene);
    void buildCausticMesh();
    void buildDialMesh();
    void buildPegMesh();
    void buildHubMesh();
    void buildPointerMesh();
    void destroyMesh(MeshBuffer& mesh);

    bool initialized_ = false;
    bool initFailed_ = false;

    // Clean transparent ripple + settle sparks (no murky shadow halo)
    GLuint backdropProgram_ = 0;
    GLuint emptyVao_ = 0;
    GLint bdResolutionLoc_ = -1;
    GLint bdCenterLoc_ = -1;
    GLint bdScaleLoc_ = -1;
    GLint bdSettleLoc_ = -1;
    GLint bdPrimaryLoc_ = -1;
    GLint bdTertiaryLoc_ = -1;
    GLint bdRipplesLoc_ = -1;
    GLint bdParticleCountLoc_ = -1;
    GLint bdParticlesALoc_ = -1;
    GLint bdParticlesBLoc_ = -1;

    // World-space stained-glass caustic & soft elevation cushion beneath 3D crystal disc
    GLuint causticProgram_ = 0;
    GLint cViewProjLoc_ = -1;
    GLint cModelLoc_ = -1;
    GLint cPrimaryLoc_ = -1;
    GLint cTiltLoc_ = -1;
    GLint cIsDarkLoc_ = -1;
    GLint cHasTexLoc_ = -1;
    GLint cDialTexLoc_ = -1;
    GLint cDepthFactorLoc_ = -1;

    // Sculpted translucent crystal 2D / 2.5D / 3D wheel shader
    GLuint meshProgram_ = 0;
    GLint mViewProjLoc_ = -1;
    GLint mModelLoc_ = -1;
    GLint mCameraPosLoc_ = -1;
    GLint mPrimaryLoc_ = -1;
    GLint mSurfaceLoc_ = -1;
    GLint mOnSurfaceLoc_ = -1;
    GLint mTiltLoc_ = -1;
    GLint mIsDarkLoc_ = -1;
    GLint mHasTexLoc_ = -1;
    GLint mDialTexLoc_ = -1;
    GLint mWinnerRangeLoc_ = -1;
    GLint mSettleGlowLoc_ = -1;
    GLint mSpinEnergyLoc_ = -1;
    GLint mDepthFactorLoc_ = -1;
    GLint mPartIdLoc_ = -1;
    GLint mPassModeLoc_ = -1;
    GLint mPegCountLoc_ = -1;
    GLint mPegAnglesLoc_ = -1;
    GLint mPointerDeflectLoc_ = -1;

    MeshBuffer causticMesh_{};
    MeshBuffer dialMesh_{};
    MeshBuffer pegMesh_{};
    MeshBuffer hubMesh_{};
    MeshBuffer pointerMesh_{};

    GLuint dialTexture_ = 0;
    std::uint64_t uploadedTexRevision_ = 0;
    bool hasDialTexture_ = false;
};

}  // namespace onebox::android
