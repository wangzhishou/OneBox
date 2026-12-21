#pragma once

#include "onebox/core/Game.hpp"

namespace onebox::mathplot {

class MathPlotGame final : public IGame {
public:
    void onAttach(EngineContext& context) override;
    void onStart(EngineContext& context) override;
    void onCommand(EngineContext& context, const Command& command) override;
    void onPayload(
        EngineContext& context,
        std::uint32_t type,
        const std::uint8_t* data,
        std::size_t size
    ) override;
    void onDetach(EngineContext& context) override;
};

}  // namespace onebox::mathplot
