#pragma once

#include <array>
#include <cstdint>

#include "onebox/event/LockFreeQueue.hpp"

namespace onebox {

enum class CommonCommand : std::uint32_t {
    PointerDown = 1,
    PointerMove = 2,
    PointerUp = 3,
    Pause = 4,
    Resume = 5,
    Reset = 6,
    GameSpecific = 256,
};

struct Command {
    std::uint32_t type = 0;
    std::uint32_t payloadSize = 0;
    std::array<std::uint8_t, 64> payload{};
};

using CommandQueue = SpscRingBuffer<Command, 256>;

enum class AudioTimbre : std::uint8_t {
    Classic = 0, // 兼容存量游戏：纯净正弦 + 轻柔二次谐波
    Bell = 1,    // 光学晶体钟/玻璃马林巴：清脆泛音 + 指数衰减
    Pad = 2,     // 立体声微失谐氛围铺底和弦：慢起音 + 柔和余韵
    Bass = 3,    // 温润电子脉冲低音：基频 + 衰减泛音滤波感
    Impact = 4,  // 护盾震爆/碰撞冲击：频率滑降 + 柔和气声碎片
    Tick = 5,    // 极轻玻璃节拍微敲击：短促高通脉冲
    Marimba = 6,   // 温润水晶木琴：基频 + 极短 4 倍频敲击瞬态，专为连续解压碎砖定制
    Ceramic = 7,   // 清脆釉瓷/琉璃触击：短促高频泛音 + 柔和气声，适合挡板反弹与装甲敲击
    PrismBeam = 8, // 十字棱光束：清澈双谐波晶体扫频 + 极细玻璃气声
    Harp = 9,      // 护盾竖琴拨弦：明亮泛音衰减 + 温暖木腔基频
};

struct AudioEvent {
    float frequency = 440.0F;      // <= 0 表示平滑淡出所有活跃声部（静音/切态防爆音）
    float amplitude = 0.2F;
    float durationSeconds = 0.12F;
    float endFrequency = 0.0F;     // > 0 时启用平滑频率滑降
    float pan = 0.0F;              // -1.0 (左) .. +1.0 (右) 立体声声像
    AudioTimbre timbre = AudioTimbre::Classic;
};

using AudioEventQueue = SpscRingBuffer<AudioEvent, 512>;

}  // namespace onebox
