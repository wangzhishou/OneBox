#include "onebox/core/Engine.hpp"

#include "onebox/particles/ParticleSystem.hpp"
#include "onebox/physics/PhysicsSystem.hpp"

namespace onebox {

Engine::Engine(std::unique_ptr<IGame> game)
    : context_(registry_, events_, audioEvents_, snapshots_, grid_, systems_, worker_),
      game_(std::move(game)) {
    if (game_) game_->onAttach(context_);
    if (context_.enableDefaultParticles) events_.subscribe<ParticleSystemTag>();
}

Engine::~Engine() {
    if (game_) game_->onDetach(context_);
}

void Engine::start() {
    if (started_ || !game_) return;
    started_ = true;
    game_->onStart(context_);
}

void Engine::update(float deltaSeconds) {
    if (!started_) return;
    Command command{};
    while (commands_.pop(command)) game_->onCommand(context_, command);

    {
        std::lock_guard lock(payloadMutex_);
        drainPayloads_.swap(pendingPayloads_);
    }
    for (const auto& msg : drainPayloads_) {
        game_->onPayload(context_, msg.type, msg.data.data(), msg.data.size());
    }
    drainPayloads_.clear();

    context_.elapsedSeconds += deltaSeconds;
    for (const auto system : systems_.prePhysics()) system(context_, deltaSeconds);
    spatialGridSystem(context_, deltaSeconds);
    physicsSystem(context_, deltaSeconds);
    for (const auto system : systems_.postPhysics()) system(context_, deltaSeconds);
    if (context_.enableDefaultParticles) particleSystem(context_, deltaSeconds);
}

void Engine::prepareRender() {
    if (!started_) return;
    for (const auto system : systems_.preRender()) system(context_, 0.0F);
}

bool Engine::dispatch(const Command& command) {
    return commands_.push(command);
}

void Engine::dispatchPayload(std::uint32_t type, std::vector<std::uint8_t> data) {
    std::lock_guard lock(payloadMutex_);
    if (pendingPayloads_.size() >= 64U) {
        pendingPayloads_.erase(pendingPayloads_.begin());
    }
    pendingPayloads_.push_back(PayloadMessage{type, std::move(data)});
}

}  // namespace onebox
