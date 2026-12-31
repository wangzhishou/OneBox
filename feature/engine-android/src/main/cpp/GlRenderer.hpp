#pragma once

#include <GLES3/gl3.h>

#include <vector>

#include "GlAtmosphereRenderer.hpp"
#include "GlCompassRenderer.hpp"
#include "GlMathPlotRenderer.hpp"
#include "GlStarfieldRenderer.hpp"
#include "GlIChingRenderer.hpp"
#include "GlPianoStageRenderer.hpp"
#include "GlBoardGameRenderer.hpp"
#include "GlTileStageRenderer.hpp"
#include "GlPoemRenderer.hpp"
#include "GlSurvive3DRenderer.hpp"
#include "GlPinball3DRenderer.hpp"
#include "GlNoiseTerrainRenderer.hpp"
#include "GlBrowserStageRenderer.hpp"
#include "GlBlessingRenderer.hpp"
#include "GlMysteryBoxRenderer.hpp"
#include "GlDecisionWheelRenderer.hpp"
#include "GlZodiacRenderer.hpp"
#include "onebox/renderer/RenderGraph.hpp"

namespace onebox::android {

class GlRenderer final : public RenderBackend {
public:
    ~GlRenderer() override;

    bool initialize(int width, int height);
    void resize(int width, int height);
    void destroy();
    void clear(const Camera2D& camera) override;
    void drawDice3D(const Dice3DScene& scene) override;
    void drawMathPlot(const MathPlotScene& scene) override;
    void drawStarfield3D(const Starfield3DScene& scene) override;
    void drawZodiac3D(const Zodiac3DScene& scene) override;
    void drawCompass3D(const Compass3DScene& scene) override;
    void drawAtmosphere3D(const Atmosphere3DScene& scene) override;
    void drawIChing3D(const IChing3DScene& scene) override;
    void drawPiano3D(const Piano3DScene& scene) override;
    void drawBoardGame3D(const BoardGame3DScene& scene) override;
    void drawTileStage3D(const TileStage3DScene& scene) override;
    void drawPoem3D(const Poem3DScene& scene) override;
    void drawSurvive3D(const Survive3DScene& scene) override;
    void drawPinball3D(const Pinball3DScene& scene) override;
    void drawNoiseTerrain3D(const NoiseTerrain3DScene& scene) override;
    void drawBrowserStage3D(const BrowserStage3DScene& scene) override;
    void drawBlessing3D(const Blessing3DScene& scene) override;
    void drawMysteryBox3D(const MysteryBox3DScene& scene) override;
    void drawDecisionWheel3D(const DecisionWheel3DScene& scene) override;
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
    bool ensureDice3DResources();
    void ensureSceneDepth();
    void destroyDice3DResources();
    void drawInstances(const std::vector<SdfInstance>& instances);
    void drawFullscreen(GLuint program, GLint textureUniformLocation, GLuint texture);
    void setTarget(const Target& target);

    int width_ = 0;
    int height_ = 0;
    Target scene_;
    Target bloomA_;
    Target bloomB_;
    GLuint sceneDepthRb_ = 0;
    int sceneDepthWidth_ = 0;
    int sceneDepthHeight_ = 0;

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
    GLint compTransparentLoc_ = -1;
    GLuint vao_ = 0;
    GLuint emptyVao_ = 0;
    GLuint quadBuffer_ = 0;
    GLuint instanceBuffer_ = 0;
    std::size_t instanceBufferCapacity_ = 0;
    std::vector<float> instanceData_;

    // Lazy-initialized 3D Dice rendering resources
    bool dice3DInitialized_ = false;
    GLuint diceFloorProgram_ = 0;
    GLuint diceMeshProgram_ = 0;
    GLuint diceFloorVao_ = 0;
    GLuint diceFloorVbo_ = 0;
    GLuint diceVao_ = 0;
    GLuint diceVbo_ = 0;
    GLuint diceIbo_ = 0;
    GLsizei diceIndexCount_ = 0;

    GLint floorViewProjLoc_ = -1;
    GLint floorTableColorLoc_ = -1;
    GLint floorAccentColorLoc_ = -1;
    GLint floorIsDarkLoc_ = -1;
    GLint floorDiceCountLoc_ = -1;
    GLint floorDiceInfoLoc_ = -1;

    GLint diceViewProjLoc_ = -1;
    GLint diceModelLoc_ = -1;
    GLint diceCameraPosLoc_ = -1;
    GLint diceBodyColorLoc_ = -1;
    GLint dicePipColorLoc_ = -1;
    GLint diceRedPipColorLoc_ = -1;
    GLint diceTableColorLoc_ = -1;
    GLint diceIsDarkLoc_ = -1;
    GLint diceHighlightBoostLoc_ = -1;

    GlMathPlotRenderer mathPlotRenderer_;
    GlStarfieldRenderer starfieldRenderer_;
    GlZodiacRenderer zodiacRenderer_;
    GlCompassRenderer compassRenderer_;
    GlAtmosphereRenderer atmosphereRenderer_;
    GlIChingRenderer ichingRenderer_;
    GlPianoStageRenderer pianoStageRenderer_;
    GlBoardGameRenderer boardGameRenderer_;
    GlTileStageRenderer tileStageRenderer_;
    GlPoemRenderer poemRenderer_;
    GlSurvive3DRenderer survive3DRenderer_;
    GlPinball3DRenderer pinball3DRenderer_;
    GlNoiseTerrainRenderer noiseTerrainRenderer_;
    GlBrowserStageRenderer browserStageRenderer_;
    GlBlessingRenderer blessingRenderer_;
    GlMysteryBoxRenderer mysteryBoxRenderer_;
    GlDecisionWheelRenderer decisionWheelRenderer_;
    Vec2 cameraOffset_{};
    float toneMappingExposure_ = 1.12F;
    float bloomStrength_ = 1.0F;
    bool alignWorldToTop_ = false;
    bool fillViewport_ = false;
    bool transparentBackground_ = false;
    bool additiveBlending_ = false;
    bool directOutput_ = false;
};

}  // namespace onebox::android
