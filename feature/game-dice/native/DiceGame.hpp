#pragma once

#include "onebox/core/Game.hpp"

namespace onebox::dice {

class DiceGame final : public IGame {
public:
    void onAttach(EngineContext& context) override;
    void onStart(EngineContext& context) override;
    void onCommand(EngineContext& context, const Command& command) override;
    void onDetach(EngineContext& context) override;
};

}  // namespace onebox::dice
