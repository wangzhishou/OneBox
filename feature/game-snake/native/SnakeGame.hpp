#pragma once

#include "SnakeComponents.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::snake {

class SnakeGame final : public IGame {
public:
    void onAttach(EngineContext& context) override;
    void onStart(EngineContext& context) override;
    void onCommand(EngineContext& context, const Command& command) override;
    void onDetach(EngineContext& context) override;

private:
    void buildWorld(EngineContext& context, SnakeMode mode, bool awaitingInitialStart);
};

}  // namespace onebox::snake
