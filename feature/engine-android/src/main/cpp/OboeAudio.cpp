#include "OboeAudio.hpp"

#include <algorithm>
#include <cmath>

namespace onebox::android {
namespace {

constexpr float kTwoPi = 6.28318530718F;
constexpr float kHalfPi = 1.57079632679F;

inline float nextNoise(std::uint32_t& state) {
    state ^= state << 13U;
    state ^= state >> 17U;
    state ^= state << 5U;
    return static_cast<float>(static_cast<int32_t>(state)) * (1.0F / 2147483648.0F);
}

inline float wrapPhase(float p) {
    if (p >= kTwoPi) p -= kTwoPi * std::floor(p / kTwoPi);
    return p;
}

}  // namespace

OboeAudio::~OboeAudio() {
    stop();
}

bool OboeAudio::start() {
    if (stream_) return true;
    oboe::AudioStreamBuilder builder;
    const oboe::Result result = builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(2)
        ->setDataCallback(this)
        ->openStream(stream_);
    if (result != oboe::Result::OK) {
        stream_.reset();
        oboe::AudioStreamBuilder fallback;
        if (fallback.setDirection(oboe::Direction::Output)
                ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                ->setFormat(oboe::AudioFormat::Float)
                ->setChannelCount(2)
                ->setDataCallback(this)
                ->openStream(stream_) != oboe::Result::OK) {
            stream_.reset();
            return false;
        }
    }
    sampleRate_ = stream_->getSampleRate();
    return stream_->requestStart() == oboe::Result::OK;
}

void OboeAudio::stop() {
    if (!stream_) return;
    stream_->stop();
    stream_->close();
    stream_.reset();
    for (auto& voice : voices_) voice = {};
}

void OboeAudio::fadeAllVoices() {
    const int32_t fadeFrames = std::max(1, static_cast<int32_t>(sampleRate_ * 0.032F));
    for (auto& voice : voices_) {
        if (voice.remaining > fadeFrames) {
            voice.remaining = fadeFrames;
        }
    }
}

void OboeAudio::startVoice(const AudioEvent& event) {
    if (event.frequency <= 0.0F) {
        fadeAllVoices();
        return;
    }
    auto voice = std::find_if(voices_.begin(), voices_.end(), [](const Voice& value) {
        return value.remaining <= 0;
    });
    if (voice == voices_.end()) {
        voice = std::min_element(voices_.begin(), voices_.end(), [](const Voice& a, const Voice& b) {
            return a.remaining < b.remaining;
        });
    }
    const float panAngle = (std::clamp(event.pan, -1.0F, 1.0F) * 0.5F + 0.5F) * kHalfPi;
    voice->phase = 0.0F;
    voice->phaseDetune = 0.0F;
    voice->startFreq = std::clamp(event.frequency, 24.0F, 12000.0F);
    voice->endFreq = event.endFrequency > 0.0F ? std::clamp(event.endFrequency, 20.0F, 12000.0F) : 0.0F;
    voice->amplitude = std::clamp(event.amplitude, 0.0F, 0.85F);
    voice->gainL = std::cos(panAngle);
    voice->gainR = std::sin(panAngle);
    voice->lpNoise = 0.0F;
    voice->timbre = event.timbre;
    voice->remaining = std::max(1, static_cast<int32_t>(event.durationSeconds * static_cast<float>(sampleRate_)));
    voice->total = voice->remaining;
}

oboe::DataCallbackResult OboeAudio::onAudioReady(
    oboe::AudioStream*,
    void* audioData,
    int32_t numFrames
) {
    AudioEvent event{};
    while (events_.pop(event)) startVoice(event);

    auto* output = static_cast<float*>(audioData);
    std::fill(output, output + numFrames * 2, 0.0F);

    const float invSr = 1.0F / static_cast<float>(std::max(8000, sampleRate_));
    const float invReleaseClassic = 1.0F / (static_cast<float>(sampleRate_) * 0.045F);

    for (auto& voice : voices_) {
        if (voice.remaining <= 0) continue;
        const float invTotal = 1.0F / static_cast<float>(std::max(1, voice.total));

        for (int32_t frame = 0; frame < numFrames; ++frame) {
            if (voice.remaining <= 0) break;
            const float progress = 1.0F - static_cast<float>(voice.remaining) * invTotal;
            const float freq = voice.endFreq > 0.0F
                ? (voice.startFreq + (voice.endFreq - voice.startFreq) * progress * progress)
                : voice.startFreq;
            const float step = kTwoPi * freq * invSr;

            float sampleL = 0.0F;
            float sampleR = 0.0F;

            switch (voice.timbre) {
                case AudioTimbre::Bell: {
                    // 光学晶体钟：极快起音 + 指数柔衰减 + 轻盈高次玻璃泛音
                    const float attack = std::min(1.0F, progress * 90.0F);
                    const float decay = std::exp(-progress * 4.6F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float shimmer = std::exp(-progress * 10.5F);
                    const float s = (std::sin(voice.phase) * 0.72F
                        + std::sin(voice.phase * 2.0F) * 0.22F * shimmer
                        + std::sin(voice.phase * 3.01F) * 0.10F * shimmer) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Pad: {
                    // 温润立体声铺底和弦：慢起音 + 余弦收尾 + 左右微失谐空间感
                    const float attack = std::min(1.0F, progress * 4.2F);
                    const float release = std::min(1.0F, (1.0F - progress) * 2.8F);
                    const float env = attack * release * voice.amplitude;
                    const float lOsc = std::sin(voice.phase) * 0.78F + std::sin(voice.phase * 2.0F) * 0.14F;
                    const float rOsc = std::sin(voice.phaseDetune) * 0.78F + std::sin(voice.phaseDetune * 2.0F) * 0.14F;
                    sampleL = lOsc * env * voice.gainL;
                    sampleR = rOsc * env * voice.gainR;
                    voice.phaseDetune = wrapPhase(voice.phaseDetune + step * 1.0032F);
                    break;
                }
                case AudioTimbre::Bass: {
                    // 柔和低音脉冲：基频饱满 + 谐波随时间快速收暗模拟低通滤波
                    const float attack = std::min(1.0F, progress * 65.0F);
                    const float decay = std::exp(-progress * 3.4F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float warm2 = std::exp(-progress * 8.0F);
                    const float s = (std::sin(voice.phase) * 0.84F
                        + std::sin(voice.phase * 2.0F) * 0.24F * warm2) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Impact: {
                    // 护盾震爆/碰撞：下潜低频共鸣 + 低通玻璃微气声
                    const float attack = std::min(1.0F, progress * 120.0F);
                    const float decay = std::exp(-progress * 5.2F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float rawN = nextNoise(noiseState_);
                    voice.lpNoise += (rawN - voice.lpNoise) * 0.18F;
                    const float noiseEnv = std::exp(-progress * 11.0F);
                    const float s = (std::sin(voice.phase) * 0.78F + voice.lpNoise * 0.45F * noiseEnv) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Tick: {
                    // 极轻玻璃节拍点：短促高频敲击 + 轻柔高通微尘
                    const float attack = std::min(1.0F, progress * 160.0F);
                    const float decay = std::exp(-progress * 9.5F);
                    const float env = attack * decay * voice.amplitude;
                    const float rawN = nextNoise(noiseState_);
                    const float hp = rawN - voice.lpNoise;
                    voice.lpNoise += (rawN - voice.lpNoise) * 0.35F;
                    const float s = (std::sin(voice.phase) * 0.55F + hp * 0.28F) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Marimba: {
                    // 温润水晶木琴：饱满基频 + 极短 4 倍频敲击瞬态 + 柔和二次泛音
                    const float attack = std::min(1.0F, progress * 110.0F);
                    const float decay = std::exp(-progress * 4.4F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float strike = std::exp(-progress * 26.0F);
                    const float shimmer = std::exp(-progress * 9.0F);
                    const float s = (std::sin(voice.phase) * 0.78F
                        + std::sin(voice.phase * 2.0F) * 0.14F * shimmer
                        + std::sin(voice.phase * 4.0F) * 0.24F * strike) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Ceramic: {
                    // 清脆釉瓷/琉璃触击：基频 + 2.756x 非谐玻璃泛音 + 极短微滤噪点击
                    const float attack = std::min(1.0F, progress * 180.0F);
                    const float decay = std::exp(-progress * 8.2F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float rawN = nextNoise(noiseState_);
                    voice.lpNoise += (rawN - voice.lpNoise) * 0.28F;
                    const float clickEnv = std::exp(-progress * 32.0F);
                    const float s = (std::sin(voice.phase) * 0.62F
                        + std::sin(voice.phase * 2.756F) * 0.26F * std::exp(-progress * 14.0F)
                        + voice.lpNoise * 0.24F * clickEnv) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Classic:
                default: {
                    const float attack = std::min(1.0F, progress * 45.0F);
                    const float release = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * release * voice.amplitude;
                    const float s = (std::sin(voice.phase) + std::sin(voice.phase * 2.0F) * 0.16F) * env;
                    sampleL = s;
                    sampleR = s;
                    break;
                }
            }

            output[frame * 2] += sampleL;
            output[frame * 2 + 1] += sampleR;
            voice.phase = wrapPhase(voice.phase + step);
            --voice.remaining;
        }
    }

    // 柔和软限幅（tanh 近似），多声部叠加永不削波爆音
    for (int32_t index = 0; index < numFrames * 2; ++index) {
        const float x = output[index];
        output[index] = x / (1.0F + std::abs(x) * 0.32F);
    }
    return oboe::DataCallbackResult::Continue;
}

}  // namespace onebox::android
