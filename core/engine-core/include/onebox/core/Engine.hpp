#pragma once

#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>

#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox {

class Engine {
public:
    explicit Engine(std::unique_ptr<IGame> game);
    ~Engine();

    void start();
    void update(float deltaSeconds);
    void prepareRender();
    bool dispatch(const Command& command);
    void dispatchPayload(std::uint32_t type, std::vector<std::uint8_t> data);

    EngineContext& context() { return context_; }
    AudioEventQueue& audioEvents() { return audioEvents_; }

private:
    struct PayloadMessage {
        std::uint32_t type = 0;
        std::vector<std::uint8_t> data;
    };

    Registry registry_;
    CollisionEventBus events_;
    CommandQueue commands_;
    AudioEventQueue audioEvents_;
    SnapshotPublisher snapshots_;
    UniformGrid grid_;
    WorkerThread worker_;
    SystemScheduler systems_;
    EngineContext context_;
    std::unique_ptr<IGame> game_;
    std::mutex payloadMutex_;
    std::vector<PayloadMessage> pendingPayloads_;
    std::vector<PayloadMessage> drainPayloads_;
    bool started_ = false;
};

}  // namespace onebox
