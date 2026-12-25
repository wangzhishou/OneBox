#include "SurviveGame.hpp"

#include <algorithm>
#include <cstring>
#include <memory>
#include <random>

#include "SurviveSystems.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::survive30s {
namespace {

float readFloat(const Command& command, std::size_t offset) {
    float value = 0.0F;
    if (command.payloadSize >= offset + sizeof(float)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(float));
    }
    return value;
}

std::uint32_t readUInt32(const Command& command, std::size_t offset) {
    std::uint32_t value = 0;
    if (command.payloadSize >= offset + sizeof(value)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(value));
    }
    return value;
}

std::array<float, 4> readColor(const Command& command, std::size_t offset) {
    const std::uint32_t argb = readUInt32(command, offset);
    return {
        static_cast<float>((argb >> 16U) & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 8U) & 0xFFU) / 255.0F,
        static_cast<float>(argb & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 24U) & 0xFFU) / 255.0F,
    };
}

struct SurviveRegistrar {
    SurviveRegistrar() {
        GameRegistry::registerGame("survive30s", [] { return std::make_unique<SurviveGame>(); });
    }
};

const SurviveRegistrar registrar;

}  // namespace

void SurviveGame::onAttach(EngineContext& context) {
    context.audioEnabled = true;
    context.gravity = {};
    context.systems().addPrePhysics(simulationSystem);
    context.systems().addPostPhysics(renderSceneSystem);
    context.systems().addPostPhysics(snapshotSystem);
}

void SurviveGame::onStart(EngineContext& context) {
    buildWorld(context, GamePhase::Idle);
}

void SurviveGame::onCommand(EngineContext& context, const Command& command) {
    auto* gameState = state(context);
    if (!gameState) return;

    if (command.type == kGameCommandTheme) {
        if (command.payloadSize >= 52U) {
            gameState->palette.primaryContainer = readColor(command, 0);
            gameState->palette.onPrimaryContainer = readColor(command, 4);
            gameState->palette.secondaryContainer = readColor(command, 8);
            gameState->palette.onSecondaryContainer = readColor(command, 12);
            gameState->palette.tertiaryContainer = readColor(command, 16);
            gameState->palette.onTertiaryContainer = readColor(command, 20);
            gameState->palette.neutralContainer = readColor(command, 24);
            gameState->palette.onNeutralContainer = readColor(command, 28);
            gameState->palette.errorContainer = readColor(command, 32);
            gameState->palette.onErrorContainer = readColor(command, 36);
            gameState->palette.player = readColor(command, 40);
            gameState->palette.surface = readColor(command, 44);
            gameState->palette.isDarkTheme = readFloat(command, 48);
            applyPalette(context);
        }
        return;
    }

    if (command.type == kGameCommandViewport) {
        if (command.payloadSize >= 16U) {
            gameState->viewportWidth = std::max(1.0F, readFloat(command, 0));
            gameState->viewportHeight = std::max(1.0F, readFloat(command, 4));
            gameState->safeTopNorm = std::clamp(readFloat(command, 8), 0.04F, 0.30F);
            gameState->safeBottomNorm = std::clamp(readFloat(command, 12), 0.01F, 0.25F);
            gameState->viewportInitialized = true;
            updateWorldBounds(*gameState);
        }
        return;
    }

    if (command.type == kGameCommandOverlayDim) {
        if (command.payloadSize >= 4U) {
            gameState->targetOverlayDim = std::clamp(readFloat(command, 0), 0.0F, 1.0F);
        }
        return;
    }

    if (command.type == kGameCommandMute) {
        if (command.payloadSize >= 4U) {
            gameState->soundMuted = readUInt32(command, 0) != 0U;
            if (gameState->soundMuted) fadeAudio(context);
        }
        return;
    }

    if (command.type == kGameCommandDragDelta) {
        if (command.payloadSize >= 8U && gameState->phase == GamePhase::Playing) {
            const float pxPerUnit = computePxPerUnit(*gameState);
            const float dx = readFloat(command, 0) / pxPerUnit;
            const float dy = readFloat(command, 4) / pxPerUnit;
            gameState->playerTarget.x = std::clamp(
                gameState->playerTarget.x + dx,
                -gameState->worldHalfW + kPlayerRadius,
                gameState->worldHalfW - kPlayerRadius
            );
            gameState->playerTarget.y = std::clamp(
                gameState->playerTarget.y + dy,
                playMinZ(*gameState),
                playMaxZ(*gameState)
            );
            gameState->pointerDown = true;
        }
        return;
    }

    if (command.type == kGameCommandRevive) {
        if (gameState->phase == GamePhase::GameOver) {
            gameState->phase = GamePhase::Playing;
            gameState->invincibleSeconds = 2.0F;
            gameState->dangerLevel = 0.0F;
            gameState->cameraTrauma = 0.45F;
            addRipple(*gameState, gameState->playerPos, 1.0F);
            spawnBurstParticles(
                *gameState,
                gameState->playerPos,
                22,
                0.7F,
                2.0F,
                0.018F,
                0.036F,
                gameState->palette.primaryContainer,
                1.0F
            );
            clearNearbyObstacles(context);
            pushAudio(context, 587.33F, 0.14F, 0.24F, AudioTimbre::Bell, -0.25F);
            pushAudio(context, 880.00F, 0.14F, 0.30F, AudioTimbre::Bell, 0.25F);
            pushAudio(context, 1174.66F, 0.12F, 0.40F, AudioTimbre::Bell, 0.0F);
        }
        return;
    }

    const auto type = static_cast<CommonCommand>(command.type);
    if (type == CommonCommand::PointerDown) {
        if (gameState->phase == GamePhase::Playing) {
            gameState->pointerDown = true;
        }
        return;
    }
    if (type == CommonCommand::PointerUp) {
        gameState->pointerDown = false;
        return;
    }
    if (type == CommonCommand::PointerMove) {
        if (gameState->phase == GamePhase::Playing) {
            const float normX = std::clamp(readFloat(command, 0), 0.0F, 1.0F);
            const float normY = std::clamp(readFloat(command, sizeof(float)), 0.0F, 1.0F);
            const Vec2 world = screenPxToWorld(
                *gameState,
                normX * gameState->viewportWidth,
                normY * gameState->viewportHeight
            );
            gameState->playerTarget = {
                std::clamp(world.x, -gameState->worldHalfW + kPlayerRadius, gameState->worldHalfW - kPlayerRadius),
                std::clamp(world.y, playMinZ(*gameState), playMaxZ(*gameState)),
            };
            gameState->pointerDown = true;
        }
        return;
    }
    if (type == CommonCommand::Pause) {
        if (gameState->phase == GamePhase::Playing) {
            gameState->phase = GamePhase::Paused;
            gameState->pointerDown = false;
            fadeAudio(context);
        }
        return;
    }
    if (type == CommonCommand::Resume) {
        if (gameState->phase == GamePhase::Paused) {
            gameState->phase = GamePhase::Playing;
        }
        return;
    }
    if (type == CommonCommand::Reset) {
        buildWorld(context, GamePhase::Playing);
    }
}

void SurviveGame::onDetach(EngineContext& context) {
    context.registry().clear();
    context.events().clear();
}

void SurviveGame::buildWorld(EngineContext& context, GamePhase phase) {
    SurvivePalette palette{};
    bool viewportInit = false;
    float viewW = 1080.0F;
    float viewH = 2400.0F;
    float safeTop = 0.11F;
    float safeBottom = 0.04F;
    float dim = 0.0F;
    float targetDim = 0.0F;
    bool muted = false;
    float preservedVisualTime = 0.0F;
    if (const auto* current = state(context)) {
        palette = current->palette;
        viewportInit = current->viewportInitialized;
        viewW = current->viewportWidth;
        viewH = current->viewportHeight;
        safeTop = current->safeTopNorm;
        safeBottom = current->safeBottomNorm;
        dim = current->overlayDim;
        targetDim = current->targetOverlayDim;
        muted = current->soundMuted;
        preservedVisualTime = current->visualTime;
    }

    auto& registry = context.registry();
    registry.clear();
    context.events().clear();

    const Entity stateEntity = registry.create();
    auto& gameState = registry.add<SurviveState>(stateEntity);
    gameState.sceneEntity = stateEntity;
    gameState.phase = phase;
    gameState.palette = palette;
    gameState.viewportInitialized = viewportInit;
    gameState.viewportWidth = viewW;
    gameState.viewportHeight = viewH;
    gameState.safeTopNorm = safeTop;
    gameState.safeBottomNorm = safeBottom;
    gameState.overlayDim = dim;
    gameState.targetOverlayDim = targetDim;
    gameState.soundMuted = muted;
    gameState.visualTime = preservedVisualTime;
    updateWorldBounds(gameState);

    const float startZ = std::clamp(gameState.worldHalfH * 0.34F, 0.35F, playMaxZ(gameState) - 0.12F);
    gameState.playerPos = {0.0F, startZ};
    gameState.playerTarget = {0.0F, startZ};

    registry.add<Camera2D>(stateEntity);
    registry.add<Survive3DScene>(stateEntity);

    std::random_device randomDevice;
    gameState.randomState = randomDevice() | 1U;
    initDemoOrbs(gameState);

    for (auto& ripple : gameState.ripples) ripple.ageSeconds = -1.0F;
    for (auto& filament : gameState.filaments) filament.alpha = 0.0F;

    if (phase == GamePhase::Playing) {
        addRipple(gameState, gameState.playerPos, 0.0F);
        fadeAudio(context);
        pushAudio(context, 587.33F, 0.11F, 0.22F, AudioTimbre::Bell, -0.20F);
        pushAudio(context, 880.00F, 0.10F, 0.28F, AudioTimbre::Bell, 0.20F);
    }

    applyPalette(context);
}

}  // namespace onebox::survive30s
