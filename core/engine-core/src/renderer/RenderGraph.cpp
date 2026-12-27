#include "onebox/renderer/RenderGraph.hpp"

namespace onebox {
namespace {

SdfInstance makeInstance(Entity entity, const Registry& registry) {
    const auto& transform = *registry.get<Transform>(entity);
    const auto& render = *registry.get<GlowRender>(entity);
    return {
        transform.position,
        render.size,
        transform.rotation,
        render.shape,
        render.emissive,
        render.sphericalShading,
        render.color,
        render.accentColor,
    };
}

}  // namespace

void ClearPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& cameras = registry.pool<Camera2D>();
    if (cameras.empty()) {
        backend.clear(Camera2D{});
        return;
    }
    backend.clear(cameras.front());
}

void Dice3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Dice3DScene>();
    if (scenes.empty()) return;
    backend.drawDice3D(scenes.front());
}

void MathPlotPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<MathPlotScene>();
    if (scenes.empty()) return;
    backend.drawMathPlot(scenes.front());
}

void Starfield3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Starfield3DScene>();
    if (scenes.empty()) return;
    backend.drawStarfield3D(scenes.front());
}

void Zodiac3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Zodiac3DScene>();
    if (scenes.empty()) return;
    backend.drawZodiac3D(scenes.front());
}

void Compass3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Compass3DScene>();
    if (scenes.empty()) return;
    backend.drawCompass3D(scenes.front());
}

void Atmosphere3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Atmosphere3DScene>();
    if (scenes.empty()) return;
    backend.drawAtmosphere3D(scenes.front());
}

void IChing3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<IChing3DScene>();
    if (scenes.empty()) return;
    backend.drawIChing3D(scenes.front());
}

void Piano3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Piano3DScene>();
    if (scenes.empty()) return;
    backend.drawPiano3D(scenes.front());
}

void Poem3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Poem3DScene>();
    if (scenes.empty()) return;
    backend.drawPoem3D(scenes.front());
}

void NoiseTerrain3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<NoiseTerrain3DScene>();
    if (scenes.empty()) return;
    backend.drawNoiseTerrain3D(scenes.front());
}

void BrowserStage3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<BrowserStage3DScene>();
    if (scenes.empty()) return;
    backend.drawBrowserStage3D(scenes.front());
}

void Blessing3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Blessing3DScene>();
    if (scenes.empty()) return;
    backend.drawBlessing3D(scenes.front());
}

void MysteryBox3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<MysteryBox3DScene>();
    if (scenes.empty()) return;
    backend.drawMysteryBox3D(scenes.front());
}

void DecisionWheel3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<DecisionWheel3DScene>();
    if (scenes.empty()) return;
    backend.drawDecisionWheel3D(scenes.front());
}

void BoardGame3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<BoardGame3DScene>();
    if (scenes.empty()) return;
    backend.drawBoardGame3D(scenes.front());
}

void TileStage3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<TileStage3DScene>();
    if (scenes.empty()) return;
    backend.drawTileStage3D(scenes.front());
}

void Survive3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Survive3DScene>();
    if (scenes.empty()) return;
    backend.drawSurvive3D(scenes.front());
}

void Pinball3DPass::execute(const Registry& registry, RenderBackend& backend) {
    const auto& scenes = registry.pool<Pinball3DScene>();
    if (scenes.empty()) return;
    backend.drawPinball3D(scenes.front());
}

void SDFBatchPass::execute(const Registry& registry, RenderBackend& backend) {
    instances_.clear();
    const auto& renders = registry.pool<GlowRender>();
    const auto& particles = registry.pool<Particle>();
    const auto& transforms = registry.pool<Transform>();
    if (instances_.capacity() < renders.entities().size()) {
        instances_.reserve(renders.entities().size());
    }
    for (const Entity entity : renders.entities()) {
        if (particles.contains(entity) || !transforms.contains(entity)) continue;
        instances_.push_back(makeInstance(entity, registry));
    }
    backend.drawSdfBatch(instances_);
}

void ParticlePass::execute(const Registry& registry, RenderBackend& backend) {
    instances_.clear();
    const auto& particles = registry.pool<Particle>();
    if (particles.empty()) return;
    const auto& transforms = registry.pool<Transform>();
    const auto& renders = registry.pool<GlowRender>();
    if (instances_.capacity() < particles.entities().size()) {
        instances_.reserve(particles.entities().size());
    }
    for (const Entity entity : particles.entities()) {
        if (!transforms.contains(entity) || !renders.contains(entity)) continue;
        instances_.push_back(makeInstance(entity, registry));
    }
    backend.drawParticles(instances_);
}

void PostProcessPass::execute(const Registry&, RenderBackend& backend) {
    backend.postProcess(enabled_);
}

void RenderGraph::addPass(std::unique_ptr<RenderPass> pass) {
    passes_.push_back(std::move(pass));
}

void RenderGraph::execute(const Registry& registry, RenderBackend& backend) {
    for (auto& pass : passes_) pass->execute(registry, backend);
}

}  // namespace onebox
