#pragma once

#include <array>
#include <memory>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/ecs/Registry.hpp"

namespace onebox {

struct SdfInstance {
    Vec2 position{};
    Vec2 size{};
    float rotation = 0.0F;
    SdfShape shape = SdfShape::Circle;
    float emissive = 0.0F;
    float sphericalShading = 0.0F;
    std::array<float, 4> color{};
    std::array<float, 4> accentColor{};
};

class RenderBackend {
public:
    virtual ~RenderBackend() = default;
    virtual void clear(const Camera2D& camera) = 0;
    virtual void drawDice3D(const Dice3DScene& scene) { (void)scene; }
    virtual void drawMathPlot(const MathPlotScene& scene) { (void)scene; }
    virtual void drawStarfield3D(const Starfield3DScene& scene) { (void)scene; }
    virtual void drawZodiac3D(const Zodiac3DScene& scene) { (void)scene; }
    virtual void drawCompass3D(const Compass3DScene& scene) { (void)scene; }
    virtual void drawAtmosphere3D(const Atmosphere3DScene& scene) { (void)scene; }
    virtual void drawIChing3D(const IChing3DScene& scene) { (void)scene; }
    virtual void drawPiano3D(const Piano3DScene& scene) { (void)scene; }
    virtual void drawBoardGame3D(const BoardGame3DScene& scene) { (void)scene; }
    virtual void drawTileStage3D(const TileStage3DScene& scene) { (void)scene; }
    virtual void drawPoem3D(const Poem3DScene& scene) { (void)scene; }
    virtual void drawSurvive3D(const Survive3DScene& scene) { (void)scene; }
    virtual void drawPinball3D(const Pinball3DScene& scene) { (void)scene; }
    virtual void drawNoiseTerrain3D(const NoiseTerrain3DScene& scene) { (void)scene; }
    virtual void drawBrowserStage3D(const BrowserStage3DScene& scene) { (void)scene; }
    virtual void drawBlessing3D(const Blessing3DScene& scene) { (void)scene; }
    virtual void drawMysteryBox3D(const MysteryBox3DScene& scene) { (void)scene; }
    virtual void drawDecisionWheel3D(const DecisionWheel3DScene& scene) { (void)scene; }
    virtual void drawSdfBatch(const std::vector<SdfInstance>& instances) = 0;
    virtual void drawParticles(const std::vector<SdfInstance>& instances) = 0;
    virtual void postProcess(bool bloomEnabled) = 0;
};

class RenderPass {
public:
    virtual ~RenderPass() = default;
    virtual void execute(const Registry& registry, RenderBackend& backend) = 0;
};

class ClearPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Dice3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class MathPlotPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Starfield3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Zodiac3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Compass3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Atmosphere3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class IChing3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Piano3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class BoardGame3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class TileStage3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Poem3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Survive3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Pinball3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class NoiseTerrain3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class BrowserStage3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class Blessing3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class MysteryBox3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class DecisionWheel3DPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;
};

class SDFBatchPass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;

private:
    std::vector<SdfInstance> instances_;
};

class ParticlePass final : public RenderPass {
public:
    void execute(const Registry& registry, RenderBackend& backend) override;

private:
    std::vector<SdfInstance> instances_;
};

class PostProcessPass final : public RenderPass {
public:
    explicit PostProcessPass(bool enabled = true) : enabled_(enabled) {}
    void execute(const Registry& registry, RenderBackend& backend) override;

private:
    bool enabled_;
};

class RenderGraph {
public:
    void addPass(std::unique_ptr<RenderPass> pass);
    void execute(const Registry& registry, RenderBackend& backend);

private:
    std::vector<std::unique_ptr<RenderPass>> passes_;
};

}  // namespace onebox
