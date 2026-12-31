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

void OboeAudio::clearReverb() {
    for (auto& buf : combBufL_) buf.fill(0.0F);
    for (auto& buf : combBufR_) buf.fill(0.0F);
    combIdxL_.fill(0);
    combIdxR_.fill(0);
    combLpL_.fill(0.0F);
    combLpR_.fill(0.0F);
    masterLpL_ = 0.0F;
    masterLpR_ = 0.0F;
    smoothVoiceGain_ = 1.0F;
}

bool OboeAudio::start() {
    if (stream_) return true;
    clearReverb();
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
    clearReverb();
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
    // 旋律性琉璃音色注入 ±5 cents 微音高与 ±6% 力度人性化，消除电子机械感
    const bool melodic = event.timbre == AudioTimbre::Bell
        || event.timbre == AudioTimbre::Marimba
        || event.timbre == AudioTimbre::Ceramic
        || event.timbre == AudioTimbre::Harp;
    const float pitchJitter = melodic ? (1.0F + nextNoise(noiseState_) * 0.0028F) : 1.0F;
    const float ampJitter = melodic ? (1.0F + nextNoise(noiseState_) * 0.055F) : 1.0F;

    const float panAngle = (std::clamp(event.pan, -1.0F, 1.0F) * 0.5F + 0.5F) * kHalfPi;
    voice->phase = 0.0F;
    voice->phaseDetune = 0.0F;
    voice->startFreq = std::clamp(event.frequency * pitchJitter, 24.0F, 12000.0F);
    voice->endFreq = event.endFrequency > 0.0F ? std::clamp(event.endFrequency * pitchJitter, 20.0F, 12000.0F) : 0.0F;
    voice->amplitude = std::clamp(event.amplitude * ampJitter, 0.0F, 0.85F);
    voice->gainL = std::cos(panAngle);
    voice->gainR = std::sin(panAngle);
    voice->lpNoise = 0.0F;
    voice->timbre = event.timbre;
    voice->remaining = std::max(1, static_cast<int32_t>(event.durationSeconds * static_cast<float>(sampleRate_)));
    voice->total = voice->remaining;
}

float OboeAudio::processReverbChannel(
    std::array<std::array<float, 1664>, 4>& buffers,
    const std::array<int, 4>& lengths,
    std::array<int, 4>& indices,
    std::array<float, 4>& lowpass,
    float input
) {
    float sum = 0.0F;
    for (std::size_t k = 0; k < 4; ++k) {
        auto& buf = buffers[k];
        int idx = indices[k];
        const float out = buf[static_cast<std::size_t>(idx)];
        const float lp = out * 0.46F + lowpass[k] * 0.54F;
        lowpass[k] = lp;
        buf[static_cast<std::size_t>(idx)] = input + lp * 0.60F;
        ++idx;
        if (idx >= lengths[k]) idx = 0;
        indices[k] = idx;
        sum += out;
    }
    return sum * 0.25F;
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
                    const float attack = std::min(1.0F, progress * 90.0F);
                    const float decay = std::exp(-progress * 4.5F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float shimmer = std::exp(-progress * 10.0F);
                    const float s = (std::sin(voice.phase) * 0.72F
                        + std::sin(voice.phase * 2.0F) * 0.22F * shimmer
                        + std::sin(voice.phase * 3.01F) * 0.10F * shimmer) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Pad: {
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
                    // 温润轻木/玻璃轻触，去刺耳高通白噪
                    const float attack = std::min(1.0F, progress * 140.0F);
                    const float decay = std::exp(-progress * 10.5F);
                    const float env = attack * decay * voice.amplitude;
                    const float s = (std::sin(voice.phase) * 0.82F
                        + std::sin(voice.phase * 2.0F) * 0.14F * std::exp(-progress * 18.0F)) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Marimba: {
                    // 温润木琴：饱满基频 + 柔和二次泛音，极轻瞬态不刺耳
                    const float attack = std::min(1.0F, progress * 95.0F);
                    const float decay = std::exp(-progress * 4.5F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float strike = std::exp(-progress * 30.0F);
                    const float shimmer = std::exp(-progress * 10.0F);
                    const float s = (std::sin(voice.phase) * 0.84F
                        + std::sin(voice.phase * 2.0F) * 0.14F * shimmer
                        + std::sin(voice.phase * 3.0F) * 0.10F * strike) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::Ceramic: {
                    // 温润釉瓷触击：柔和二次谐波，去除尖锐非谐高频啸叫
                    const float attack = std::min(1.0F, progress * 150.0F);
                    const float decay = std::exp(-progress * 8.5F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float s = (std::sin(voice.phase) * 0.78F
                        + std::sin(voice.phase * 2.0F) * 0.18F * std::exp(-progress * 14.0F)) * env;
                    sampleL = s * voice.gainL;
                    sampleR = s * voice.gainR;
                    break;
                }
                case AudioTimbre::PrismBeam: {
                    // 柔和晶体光束：温暖五度+八度谐波扫频，零刺耳高频噪
                    const float attack = std::min(1.0F, progress * 110.0F);
                    const float decay = std::exp(-progress * 4.4F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float sL = (std::sin(voice.phase) * 0.68F
                        + std::sin(voice.phase * 1.5F) * 0.22F * std::exp(-progress * 6.0F)
                        + std::sin(voice.phase * 2.0F) * 0.10F * std::exp(-progress * 9.0F)) * env;
                    const float sR = (std::sin(voice.phaseDetune) * 0.68F
                        + std::sin(voice.phaseDetune * 1.5F) * 0.22F * std::exp(-progress * 6.0F)
                        + std::sin(voice.phaseDetune * 2.0F) * 0.10F * std::exp(-progress * 9.0F)) * env;
                    sampleL = sL * voice.gainL;
                    sampleR = sR * voice.gainR;
                    voice.phaseDetune = wrapPhase(voice.phaseDetune + step * 1.0038F);
                    break;
                }
                case AudioTimbre::Harp: {
                    // 竖琴/琉璃拨弦：清亮二次与三次泛音迅速软化，余韵温润绵长
                    const float attack = std::min(1.0F, progress * 120.0F);
                    const float decay = std::exp(-progress * 3.6F);
                    const float tail = std::min(1.0F, static_cast<float>(voice.remaining) * invReleaseClassic);
                    const float env = attack * decay * tail * voice.amplitude;
                    const float h2 = std::exp(-progress * 6.5F);
                    const float h3 = std::exp(-progress * 12.0F);
                    const float s = (std::sin(voice.phase) * 0.72F
                        + std::sin(voice.phase * 2.0F) * 0.24F * h2
                        + std::sin(voice.phase * 3.0F) * 0.12F * h3) * env;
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

    // 多声部自动增益均衡 + 柔顺低通滤波（约 3.6kHz 滚降，根治 Pad 扬声器多球刺耳啸叫）+ 立体声轻混响
    int activeVoices = 0;
    for (const auto& voice : voices_) {
        if (voice.remaining > 0) ++activeVoices;
    }
    const float targetGain = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(activeVoices) * 0.52F));
    const float lpAlpha = std::clamp(22000.0F * invSr, 0.25F, 0.48F);

    for (int32_t frame = 0; frame < numFrames; ++frame) {
        smoothVoiceGain_ += (targetGain - smoothVoiceGain_) * 0.008F;
        const float dryL = output[frame * 2] * smoothVoiceGain_;
        const float dryR = output[frame * 2 + 1] * smoothVoiceGain_;
        const float wetL = processReverbChannel(combBufL_, kCombLenL, combIdxL_, combLpL_, dryL * 0.80F + dryR * 0.20F);
        const float wetR = processReverbChannel(combBufR_, kCombLenR, combIdxR_, combLpR_, dryR * 0.80F + dryL * 0.20F);
        const float rawL = dryL + wetL * 0.11F;
        const float rawR = dryR + wetR * 0.11F;
        masterLpL_ += (rawL - masterLpL_) * lpAlpha;
        masterLpR_ += (rawR - masterLpR_) * lpAlpha;
        output[frame * 2] = std::tanh(masterLpL_ * 1.10F) * 0.86F;
        output[frame * 2 + 1] = std::tanh(masterLpR_ * 1.10F) * 0.86F;
    }
    return oboe::DataCallbackResult::Continue;
}

}  // namespace onebox::android
