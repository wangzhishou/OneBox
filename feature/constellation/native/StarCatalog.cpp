#include "StarCatalog.hpp"

#include <algorithm>
#include <cmath>

namespace onebox::constellation {
namespace {

constexpr float kDegToRad = 0.017453292519943295F;

// ─── 12 黄道星座真实星表（Hipparcos / Yale Bright Star：RA, Dec, Mag, B-V, 距离光年） ───

// 0. 白羊座 Aries
constexpr CatalogStar kAriesStars[] = {
    {31.79F, 23.46F, 2.00F,  1.15F,  66.0F}, // Hamal (α Ari)
    {28.66F, 20.81F, 2.64F,  0.13F,  60.0F}, // Sheratan (β Ari)
    {28.38F, 19.29F, 3.88F, -0.04F, 164.0F}, // Mesarthim (γ Ari)
    {42.49F, 27.26F, 3.63F,  1.18F, 165.0F}, // 41 Ari
    {47.91F, 19.73F, 4.35F,  1.03F, 170.0F}, // Botein (δ Ari)
    {49.23F, 21.04F, 4.89F,  0.02F, 260.0F}, // ζ Ari
};
constexpr StarEdge kAriesEdges[] = {{2, 1}, {1, 0}, {0, 3}, {3, 4}, {4, 5}};

// 1. 金牛座 Taurus
constexpr CatalogStar kTaurusStars[] = {
    {68.98F, 16.51F, 0.85F,  1.54F,  65.0F}, // Aldebaran (α Tau) 毕宿五
    {81.57F, 28.61F, 1.65F, -0.13F, 134.0F}, // Elnath (β Tau)
    {84.41F, 21.14F, 3.00F, -0.18F, 440.0F}, // Tianguan (ζ Tau)
    {67.15F, 19.18F, 3.53F,  1.01F, 146.0F}, // Ain (ε Tau)
    {64.95F, 15.63F, 3.65F,  0.99F, 154.0F}, // Hyadum I (γ Tau)
    {65.73F, 17.54F, 3.76F,  0.98F, 153.0F}, // Hyadum II (δ Tau)
    {56.87F, 24.11F, 2.87F, -0.09F, 440.0F}, // Alcyone (η Tau 昴宿六)
    {60.17F, 12.49F, 3.41F, -0.12F, 480.0F}, // λ Tau
    {51.79F,  9.73F, 3.75F, -0.07F, 222.0F}, // ο Tau
};
constexpr StarEdge kTaurusEdges[] = {
    {1, 3}, {3, 5}, {5, 4}, {4, 0}, {0, 2}, {4, 7}, {7, 8}, {3, 6}
};

// 2. 双子座 Gemini
constexpr CatalogStar kGeminiStars[] = {
    {116.33F, 28.03F, 1.14F,  1.00F,  34.0F}, // Pollux (β Gem) 北河三
    {113.65F, 31.89F, 1.58F,  0.03F,  51.0F}, // Castor (α Gem) 北河二
    { 99.43F, 16.40F, 1.93F,  0.00F, 109.0F}, // Alhena (γ Gem)
    { 95.74F, 22.51F, 2.88F,  1.64F, 232.0F}, // Tejat (μ Gem)
    {100.98F, 25.13F, 2.98F,  1.40F, 840.0F}, // Mebsuta (ε Gem)
    {110.03F, 21.98F, 3.53F,  0.34F,  60.0F}, // Wasat (δ Gem)
    {106.03F, 20.57F, 3.79F,  0.79F, 1200.0F}, // Mekbuda (ζ Gem)
    {111.43F, 27.80F, 3.79F,  1.02F, 126.0F}, // κ Gem
    {101.32F, 12.90F, 3.36F,  0.43F,  59.0F}, // ξ Gem
    { 93.72F, 22.51F, 3.28F,  1.60F, 380.0F}, // Propus (η Gem)
};
constexpr StarEdge kGeminiEdges[] = {
    {1, 0}, {1, 4}, {4, 3}, {3, 9}, {0, 7}, {7, 5}, {5, 6}, {6, 2}, {2, 8}, {5, 4}
};

// 3. 巨蟹座 Cancer
constexpr CatalogStar kCancerStars[] = {
    {124.13F,  9.19F, 3.52F,  1.48F, 290.0F}, // Tarf (β Cnc)
    {131.17F, 18.15F, 3.94F,  1.08F, 136.0F}, // Asellus Australis (δ Cnc)
    {130.82F, 21.47F, 4.66F,  0.01F, 181.0F}, // Asellus Borealis (γ Cnc)
    {131.67F, 28.76F, 4.02F,  1.01F, 298.0F}, // ι Cnc
    {134.62F, 11.86F, 4.25F,  0.14F, 173.0F}, // Acubens (α Cnc)
    {123.06F, 17.65F, 5.10F,  0.48F,  82.0F}, // ζ Cnc
};
constexpr StarEdge kCancerEdges[] = {{3, 2}, {2, 1}, {1, 4}, {1, 0}, {2, 5}};

// 4. 狮子座 Leo
constexpr CatalogStar kLeoStars[] = {
    {152.09F, 11.97F, 1.35F, -0.11F,  79.0F}, // Regulus (α Leo) 轩辕十四
    {177.26F, 14.57F, 2.14F,  0.09F,  36.0F}, // Denebola (β Leo) 五帝座一
    {154.99F, 19.84F, 2.01F,  1.15F, 130.0F}, // Algieba (γ Leo)
    {168.53F, 20.52F, 2.56F,  0.12F,  58.0F}, // Zosma (δ Leo)
    {146.46F, 23.77F, 2.98F,  0.80F, 247.0F}, // Rasalas (ε Leo)
    {154.17F, 23.42F, 3.44F,  0.31F, 274.0F}, // Adhafera (ζ Leo)
    {151.83F, 16.76F, 3.52F, -0.02F, 1270.0F}, // η Leo
    {168.56F, 15.43F, 3.34F,  0.00F, 165.0F}, // Chertan (θ Leo)
    {148.19F, 26.01F, 3.88F,  1.22F, 124.0F}, // μ Leo
};
constexpr StarEdge kLeoEdges[] = {
    {4, 8}, {8, 5}, {5, 2}, {2, 6}, {6, 0}, {0, 7}, {7, 1}, {1, 3}, {3, 2}, {3, 7}
};

// 5. 处女座 Virgo
constexpr CatalogStar kVirgoStars[] = {
    {201.30F, -11.16F, 0.97F, -0.23F, 250.0F}, // Spica (α Vir) 角宿一
    {190.42F,  -1.45F, 2.74F,  0.36F,  38.0F}, // Porrima (γ Vir)
    {195.54F,  10.96F, 2.83F,  0.94F, 110.0F}, // Vindemiatrix (ε Vir)
    {203.67F,  -0.60F, 3.38F,  0.11F,  74.0F}, // Heze (ζ Vir)
    {193.90F,   3.40F, 3.38F,  1.58F, 198.0F}, // Auva (δ Vir)
    {177.67F,   1.76F, 3.61F,  0.55F,  36.0F}, // Zavijava (β Vir)
    {184.98F,  -0.67F, 3.89F,  0.02F, 265.0F}, // Zaniah (η Vir)
    {214.00F,  -6.00F, 4.08F,  0.51F,  72.0F}, // Syrma (ι Vir)
    {220.77F,  -5.66F, 3.88F,  0.39F,  61.0F}, // μ Vir
    {213.22F, -10.27F, 4.18F,  1.30F, 223.0F}, // κ Vir
};
constexpr StarEdge kVirgoEdges[] = {
    {5, 6}, {6, 1}, {1, 4}, {4, 2}, {4, 3}, {3, 0}, {1, 0}, {3, 7}, {7, 8}, {0, 9}, {9, 7}
};

// 6. 天秤座 Libra
constexpr CatalogStar kLibraStars[] = {
    {229.25F,  -9.38F, 2.61F, -0.11F, 185.0F}, // Zubeneschamali (β Lib)
    {222.72F, -16.04F, 2.75F,  0.15F,  76.0F}, // Zubenelgenubi (α Lib)
    {226.02F, -25.28F, 3.29F,  1.67F, 288.0F}, // Brachium (σ Lib)
    {233.88F, -14.79F, 3.91F,  1.01F, 163.0F}, // Zubenelhakrabi (γ Lib)
    {234.26F, -28.14F, 3.60F,  1.38F, 224.0F}, // υ Lib
    {238.53F, -16.73F, 4.15F,  1.01F, 165.0F}, // θ Lib
};
constexpr StarEdge kLibraEdges[] = {
    {0, 1}, {0, 3}, {1, 3}, {1, 2}, {3, 4}, {3, 5}
};

// 7. 天蝎座 Scorpio
constexpr CatalogStar kScorpioStars[] = {
    {247.35F, -26.43F, 0.96F,  1.83F, 550.0F}, // Antares (α Sco) 心宿二
    {263.40F, -37.10F, 1.63F, -0.22F, 570.0F}, // Shaula (λ Sco)
    {264.33F, -42.99F, 1.87F,  0.40F, 300.0F}, // Sargas (θ Sco)
    {240.08F, -22.62F, 2.32F, -0.12F, 444.0F}, // Dschubba (δ Sco)
    {252.54F, -34.29F, 2.29F,  1.15F,  64.0F}, // Larawag (ε Sco)
    {241.36F, -19.81F, 2.62F, -0.07F, 404.0F}, // Acrab (β Sco)
    {239.71F, -26.11F, 2.89F, -0.19F, 590.0F}, // π Sco
    {245.30F, -25.59F, 2.89F,  0.13F, 570.0F}, // Alniyat (σ Sco)
    {248.97F, -28.22F, 2.82F, -0.25F, 470.0F}, // τ Sco
    {257.96F, -43.24F, 3.33F, -0.06F, 720.0F}, // η Sco
    {265.62F, -39.03F, 2.41F, -0.22F, 480.0F}, // κ Sco
    {262.69F, -37.30F, 2.70F, -0.22F, 580.0F}, // Lesath (υ Sco)
};
constexpr StarEdge kScorpioEdges[] = {
    {5, 3}, {3, 6}, {3, 7}, {7, 0}, {0, 8}, {8, 4}, {4, 9}, {9, 2}, {2, 10}, {10, 1}, {1, 11}
};

// 8. 射手座 Sagittarius (经典茶壶 Teapot)
constexpr CatalogStar kSagittariusStars[] = {
    {276.04F, -34.38F, 1.85F, -0.03F, 143.0F}, // Kaus Australis (ε Sgr)
    {283.82F, -26.30F, 2.02F, -0.22F, 228.0F}, // Nunki (σ Sgr)
    {285.65F, -29.88F, 2.60F,  0.08F,  89.0F}, // Ascella (ζ Sgr)
    {276.99F, -25.42F, 2.81F,  1.04F,  78.0F}, // Kaus Borealis (λ Sgr)
    {275.25F, -29.83F, 2.70F,  1.38F, 348.0F}, // Kaus Media (δ Sgr)
    {271.45F, -30.42F, 2.99F,  1.00F,  97.0F}, // Alnasl (γ Sgr)
    {281.41F, -26.99F, 3.17F, -0.11F, 239.0F}, // φ Sgr
    {286.74F, -27.67F, 3.32F,  1.17F, 122.0F}, // τ Sgr
    {287.44F, -21.02F, 2.89F,  0.35F, 510.0F}, // Albaldah (π Sgr)
};
constexpr StarEdge kSagittariusEdges[] = {
    {5, 4}, {4, 3}, {3, 6}, {6, 1}, {1, 7}, {7, 2}, {2, 0}, {0, 5}, {4, 0}, {4, 6}, {6, 2}, {1, 8}
};

// 9. 摩羯座 Capricorn
constexpr CatalogStar kCapricornStars[] = {
    {326.76F, -16.13F, 2.87F,  0.29F,  39.0F}, // Deneb Algedi (δ Cap)
    {305.25F, -14.78F, 3.08F,  0.79F, 328.0F}, // Dabih (β Cap)
    {304.51F, -12.54F, 3.58F,  1.07F, 109.0F}, // Algedi (α2 Cap)
    {325.02F, -16.66F, 3.68F,  0.32F, 139.0F}, // Nashira (γ Cap)
    {319.64F, -17.23F, 4.28F,  0.90F, 115.0F}, // ι Cap
    {311.55F, -25.27F, 4.14F,  0.42F,  48.0F}, // ψ Cap
    {312.96F, -26.92F, 4.11F,  1.65F, 630.0F}, // ω Cap
    {316.48F, -17.23F, 4.07F, -0.01F, 162.0F}, // θ Cap
    {321.67F, -22.41F, 3.74F,  1.00F, 140.0F}, // ζ Cap
};
constexpr StarEdge kCapricornEdges[] = {
    {2, 1}, {1, 5}, {5, 6}, {6, 8}, {8, 3}, {3, 0}, {0, 4}, {4, 7}, {7, 1}
};

// 10. 水瓶座 Aquarius
constexpr CatalogStar kAquariusStars[] = {
    {322.89F,  -5.57F, 2.90F,  0.83F, 540.0F}, // Sadalsuud (β Aqr)
    {331.45F,  -0.32F, 2.94F,  0.98F, 520.0F}, // Sadalmelik (α Aqr)
    {343.66F, -15.82F, 3.27F,  0.05F, 160.0F}, // Skat (δ Aqr)
    {335.41F,  -1.39F, 3.84F, -0.05F, 164.0F}, // Sadachbia (γ Aqr)
    {337.21F,  -0.02F, 3.65F,  0.42F,  92.0F}, // ζ Aqr
    {338.84F,  -0.12F, 4.02F, -0.09F, 168.0F}, // η Aqr
    {311.92F,  -9.50F, 3.77F,  0.00F, 208.0F}, // Albali (ε Aqr)
    {334.21F,  -7.78F, 4.16F,  0.98F, 187.0F}, // Ancha (θ Aqr)
    {343.15F,  -7.58F, 3.74F,  1.64F, 392.0F}, // λ Aqr
    {347.36F, -21.17F, 3.69F,  1.09F, 162.0F}, // c2 Aqr
};
constexpr StarEdge kAquariusEdges[] = {
    {6, 0}, {0, 1}, {1, 3}, {3, 4}, {4, 5}, {1, 7}, {7, 8}, {8, 2}, {2, 9}
};

// 11. 双鱼座 Pisces
constexpr CatalogStar kPiscesStars[] = {
    { 30.51F,  2.76F, 3.82F,  0.03F, 151.0F}, // Alrescha (α Psc) 绳结
    { 22.87F, 15.35F, 3.62F,  0.97F, 294.0F}, // Kullat Nunu (η Psc)
    {349.29F,  3.28F, 3.70F,  0.92F, 138.0F}, // γ Psc
    {354.99F,  5.63F, 4.13F,  0.41F, 130.0F}, // ι Psc
    {359.83F,  6.86F, 4.01F,  0.42F, 104.0F}, // ω Psc
    { 12.17F,  7.58F, 4.44F,  1.50F, 305.0F}, // δ Psc
    { 15.74F,  7.89F, 4.28F,  0.96F, 190.0F}, // ε Psc
    { 26.35F,  9.16F, 4.26F,  0.96F, 258.0F}, // ο Psc
    { 19.72F, 24.58F, 4.42F,  1.08F, 179.0F}, // τ Psc
    { 18.84F, 27.26F, 4.65F,  0.04F, 340.0F}, // φ Psc
    {346.00F,  3.82F, 4.53F, -0.13F, 490.0F}, // Fumalsamakah (β Psc)
    {351.73F,  1.26F, 4.50F,  0.10F, 155.0F}, // λ Psc
};
constexpr StarEdge kPiscesEdges[] = {
    {10, 2}, {2, 11}, {11, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 0},
    {0, 7}, {7, 1}, {1, 8}, {8, 9}
};

constexpr std::array<ConstellationDef, kZodiacCount> kZodiacDefs = {{
    { 0, 0,  36.0F,  21.5F, kAriesStars,       6, kAriesEdges,       5},
    { 1, 1,  68.5F,  18.5F, kTaurusStars,      9, kTaurusEdges,      8},
    { 2, 2, 106.0F,  22.5F, kGeminiStars,     10, kGeminiEdges,     10},
    { 3, 3, 129.0F,  18.0F, kCancerStars,      6, kCancerEdges,      5},
    { 4, 0, 158.0F,  17.5F, kLeoStars,         9, kLeoEdges,        10},
    { 5, 1, 198.0F,  -2.5F, kVirgoStars,      10, kVirgoEdges,      11},
    { 6, 2, 229.0F, -17.0F, kLibraStars,       6, kLibraEdges,       6},
    { 7, 3, 252.0F, -31.0F, kScorpioStars,    12, kScorpioEdges,    11},
    { 8, 0, 281.0F, -28.0F, kSagittariusStars, 9, kSagittariusEdges,12},
    { 9, 1, 316.0F, -18.5F, kCapricornStars,   9, kCapricornEdges,   9},
    {10, 2, 333.0F,  -7.5F, kAquariusStars,   10, kAquariusEdges,    9},
    {11, 3,  12.0F,  11.0F, kPiscesStars,     12, kPiscesEdges,     11},
}};

// ─── 中国传统二十八星宿真实星表（青龙 0..6 / 玄武 7..13 / 白虎 14..20 / 朱雀 21..27） ───

// 东方青龙 (0..6): 角 亢 氐 房 心 尾 箕
constexpr CatalogStar kM00Jiao[] = {
    {201.30F, -11.16F, 0.97F, -0.23F, 250.0F}, // 角宿一 Spica
    {203.67F,  -0.60F, 3.38F,  0.11F,  74.0F}, // 角宿二 Heze
};
constexpr StarEdge kM00Edges[] = {{0, 1}};

constexpr CatalogStar kM01Kang[] = {
    {213.22F, -10.27F, 4.18F,  1.30F, 223.0F}, // 亢宿一 κ Vir
    {214.00F,  -6.00F, 4.08F,  0.51F,  72.0F}, // 亢宿二 ι Vir
    {217.05F,  -2.23F, 4.81F,  0.69F, 134.0F}, // 亢宿三 φ Vir
    {214.78F, -13.37F, 4.52F,  0.10F, 173.0F}, // 亢宿四 λ Vir
};
constexpr StarEdge kM01Edges[] = {{3, 0}, {0, 1}, {1, 2}};

constexpr CatalogStar kM02Di[] = {
    {222.72F, -16.04F, 2.75F,  0.15F,  76.0F}, // 氐宿一 α Lib
    {228.05F, -19.79F, 4.54F, -0.09F, 376.0F}, // 氐宿二 ι Lib
    {233.88F, -14.79F, 3.91F,  1.01F, 163.0F}, // 氐宿三 γ Lib
    {229.25F,  -9.38F, 2.61F, -0.11F, 185.0F}, // 氐宿四 β Lib
};
constexpr StarEdge kM02Edges[] = {{0, 1}, {1, 2}, {2, 3}, {3, 0}};

constexpr CatalogStar kM03Fang[] = {
    {239.71F, -26.11F, 2.89F, -0.19F, 590.0F}, // 房宿一 π Sco
    {239.22F, -29.21F, 3.88F, -0.20F, 470.0F}, // 房宿二 ρ Sco
    {240.08F, -22.62F, 2.32F, -0.12F, 444.0F}, // 房宿三 δ Sco
    {241.36F, -19.81F, 2.62F, -0.07F, 404.0F}, // 房宿四 β Sco
};
constexpr StarEdge kM03Edges[] = {{1, 0}, {0, 2}, {2, 3}};

constexpr CatalogStar kM04Xin[] = {
    {245.30F, -25.59F, 2.89F,  0.13F, 570.0F}, // 心宿一 σ Sco
    {247.35F, -26.43F, 0.96F,  1.83F, 550.0F}, // 心宿二 Antares
    {248.97F, -28.22F, 2.82F, -0.25F, 470.0F}, // 心宿三 τ Sco
};
constexpr StarEdge kM04Edges[] = {{0, 1}, {1, 2}};

constexpr CatalogStar kM05Wei[] = {
    {252.97F, -38.05F, 3.00F, -0.20F, 500.0F}, // 尾宿一 μ1 Sco
    {252.54F, -34.29F, 2.29F,  1.15F,  64.0F}, // 尾宿二 ε Sco
    {253.65F, -42.36F, 3.62F,  1.36F, 130.0F}, // 尾宿三 ζ Sco
    {257.96F, -43.24F, 3.33F, -0.06F, 720.0F}, // 尾宿四 η Sco
    {264.33F, -42.99F, 1.87F,  0.40F, 300.0F}, // 尾宿五 θ Sco
    {266.89F, -40.13F, 3.03F,  0.51F, 1800.0F}, // 尾宿六 ι1 Sco
    {265.62F, -39.03F, 2.41F, -0.22F, 480.0F}, // 尾宿七 κ Sco
    {263.40F, -37.10F, 1.63F, -0.22F, 570.0F}, // 尾宿八 λ Sco
    {262.69F, -37.30F, 2.70F, -0.22F, 580.0F}, // 尾宿九 υ Sco
};
constexpr StarEdge kM05Edges[] = {{1, 0}, {0, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}};

constexpr CatalogStar kM06Ji[] = {
    {271.45F, -30.42F, 2.99F,  1.00F,  97.0F}, // 箕宿一 γ Sgr
    {275.25F, -29.83F, 2.70F,  1.38F, 348.0F}, // 箕宿二 δ Sgr
    {276.04F, -34.38F, 1.85F, -0.03F, 143.0F}, // 箕宿三 ε Sgr
    {274.41F, -36.76F, 3.11F,  1.56F, 149.0F}, // 箕宿四 η Sgr
};
constexpr StarEdge kM06Edges[] = {{0, 1}, {1, 2}, {2, 3}, {3, 0}};

// 北方玄武 (7..13): 斗 牛 女 虚 危 室 壁
constexpr CatalogStar kM07Dou[] = {
    {281.41F, -26.99F, 3.17F, -0.11F, 239.0F}, // 斗宿一 φ Sgr
    {276.99F, -25.42F, 2.81F,  1.04F,  78.0F}, // 斗宿二 λ Sgr
    {273.44F, -21.06F, 3.84F,  0.22F, 3000.0F}, // 斗宿三 μ Sgr
    {283.82F, -26.30F, 2.02F, -0.22F, 228.0F}, // 斗宿四 σ Sgr
    {286.74F, -27.67F, 3.32F,  1.17F, 122.0F}, // 斗宿五 τ Sgr
    {285.65F, -29.88F, 2.60F,  0.08F,  89.0F}, // 斗宿六 ζ Sgr
};
constexpr StarEdge kM07Edges[] = {{2, 1}, {1, 0}, {0, 3}, {3, 4}, {4, 5}, {5, 0}};

constexpr CatalogStar kM08Niu[] = {
    {305.25F, -14.78F, 3.08F,  0.79F, 328.0F}, // 牛宿一 β Cap
    {304.51F, -12.54F, 3.58F,  1.07F, 109.0F}, // 牛宿二 α2 Cap
    {303.16F, -12.62F, 5.01F,  1.10F, 220.0F}, // 牛宿三 ξ2 Cap
    {306.84F, -18.21F, 5.08F, -0.06F, 660.0F}, // 牛宿四 π Cap
    {307.47F, -18.58F, 5.94F,  0.05F, 560.0F}, // 牛宿五 ο Cap
    {307.23F, -17.81F, 4.77F,  0.38F,  99.0F}, // 牛宿六 ρ Cap
};
constexpr StarEdge kM08Edges[] = {{1, 0}, {0, 5}, {5, 3}, {3, 4}, {1, 2}};

constexpr CatalogStar kM09Nv[] = {
    {311.92F,  -9.50F, 3.77F,  0.00F, 208.0F}, // 女宿一 ε Aqr
    {313.16F,  -8.98F, 4.73F,  0.32F, 155.0F}, // 女宿二 μ Aqr
    {312.01F,  -5.03F, 4.43F,  1.64F, 530.0F}, // 女宿三 3 Aqr
    {312.86F,  -5.63F, 5.95F,  0.45F, 210.0F}, // 女宿四 4 Aqr
};
constexpr StarEdge kM09Edges[] = {{0, 1}, {1, 3}, {3, 2}, {2, 0}};

constexpr CatalogStar kM10Xu[] = {
    {322.89F,  -5.57F, 2.90F,  0.83F, 540.0F}, // 虚宿一 β Aqr
    {318.96F,   5.25F, 3.92F,  0.53F, 186.0F}, // 虚宿二 α Equ
};
constexpr StarEdge kM10Edges[] = {{0, 1}};

constexpr CatalogStar kM11Wei[] = {
    {331.45F,  -0.32F, 2.94F,  0.98F, 520.0F}, // 危宿一 α Aqr
    {332.55F,   6.20F, 3.53F,  0.08F,  92.0F}, // 危宿二 θ Peg
    {326.05F,   9.88F, 2.38F,  1.52F, 690.0F}, // 危宿三 Enif ε Peg
};
constexpr StarEdge kM11Edges[] = {{0, 1}, {1, 2}};

constexpr CatalogStar kM12Shi[] = {
    {346.19F,  15.21F, 2.49F, -0.04F, 133.0F}, // 室宿一 Markab α Peg
    {345.94F,  28.08F, 2.44F,  1.67F, 196.0F}, // 室宿二 Scheat β Peg
};
constexpr StarEdge kM12Edges[] = {{0, 1}};

constexpr CatalogStar kM13Bi[] = {
    {  3.31F,  15.18F, 2.83F, -0.23F, 390.0F}, // 壁宿一 Algenib γ Peg
    {  2.10F,  29.09F, 2.07F, -0.11F,  97.0F}, // 壁宿二 Alpheratz α And
};
constexpr StarEdge kM13Edges[] = {{0, 1}};

// 西方白虎 (14..20): 奎 娄 胃 昴 毕 觜 参
constexpr CatalogStar kM14Kui[] = {
    { 12.82F,  24.27F, 4.42F,  1.57F, 340.0F}, // 奎宿一 η And
    { 13.79F,  23.40F, 4.08F,  1.24F, 134.0F}, // 奎宿二 ζ And
    { 12.45F,  30.86F, 3.27F,  1.28F, 105.0F}, // 奎宿五 δ And
    { 17.43F,  35.62F, 2.06F,  1.58F, 197.0F}, // 奎宿九 Mirach β And
    { 14.19F,  38.50F, 3.86F,  0.13F, 130.0F}, // 奎宿八 μ And
    { 12.27F,  41.08F, 4.53F, -0.15F, 680.0F}, // 奎宿七 ν And
    { 16.52F,  21.47F, 4.74F,  1.01F, 260.0F}, // 奎宿十二 τ Psc
};
constexpr StarEdge kM14Edges[] = {{0, 1}, {1, 6}, {0, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 2}};

constexpr CatalogStar kM15Lou[] = {
    { 28.66F,  20.81F, 2.64F,  0.13F,  60.0F}, // 娄宿一 β Ari
    { 28.38F,  19.29F, 3.88F, -0.04F, 164.0F}, // 娄宿二 γ Ari
    { 31.79F,  23.46F, 2.00F,  1.15F,  66.0F}, // 娄宿三 Hamal α Ari
};
constexpr StarEdge kM15Edges[] = {{1, 0}, {0, 2}};

constexpr CatalogStar kM16Wei[] = {
    { 40.85F,  27.71F, 4.65F, -0.13F, 340.0F}, // 胃宿一 35 Ari
    { 41.80F,  29.25F, 5.26F,  0.07F, 300.0F}, // 胃宿二 39 Ari
    { 42.49F,  27.26F, 3.63F,  1.18F, 165.0F}, // 胃宿三 41 Ari
};
constexpr StarEdge kM16Edges[] = {{0, 1}, {1, 2}, {2, 0}};

constexpr CatalogStar kM17Mao[] = {
    { 56.22F,  24.11F, 3.70F, -0.11F, 444.0F}, // 昴宿一 Electra
    { 56.46F,  24.37F, 3.87F, -0.07F, 444.0F}, // 昴宿四 Maia
    { 56.58F,  23.95F, 4.18F, -0.06F, 444.0F}, // 昴宿五 Merope
    { 56.87F,  24.11F, 2.87F, -0.09F, 444.0F}, // 昴宿六 Alcyone
    { 57.29F,  24.05F, 3.62F, -0.09F, 444.0F}, // 昴宿七 Atlas
};
constexpr StarEdge kM17Edges[] = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {3, 4}};

constexpr CatalogStar kM18Bi[] = {
    { 67.15F,  19.18F, 3.53F,  1.01F, 146.0F}, // 毕宿一 ε Tau
    { 65.73F,  17.54F, 3.76F,  0.98F, 153.0F}, // 毕宿三 δ Tau
    { 64.95F,  15.63F, 3.65F,  0.99F, 154.0F}, // 毕宿四 γ Tau
    { 68.98F,  16.51F, 0.85F,  1.54F,  65.0F}, // 毕宿五 Aldebaran α Tau
    { 67.16F,  15.87F, 3.40F,  0.95F, 154.0F}, // 毕宿六 θ2 Tau
    { 62.17F,   9.01F, 3.91F,  0.99F, 160.0F}, // 毕宿八 λ/ν 方向延展
};
constexpr StarEdge kM18Edges[] = {{0, 1}, {1, 2}, {2, 4}, {4, 3}, {2, 5}};

constexpr CatalogStar kM19Zi[] = {
    { 83.78F,   9.93F, 3.39F, -0.18F, 1100.0F}, // 觜宿一 Meissa λ Ori
    { 83.71F,   9.49F, 4.42F, -0.16F, 1000.0F}, // 觜宿二 φ1 Ori
    { 84.23F,   9.29F, 4.09F,  0.95F,  116.0F}, // 觜宿三 φ2 Ori
};
constexpr StarEdge kM19Edges[] = {{0, 1}, {1, 2}, {2, 0}};

constexpr CatalogStar kM20Shen[] = {
    { 84.05F,  -1.20F, 1.70F, -0.19F, 1340.0F}, // 参宿一 Alnilam ε Ori
    { 85.19F,  -1.94F, 1.77F, -0.21F, 1260.0F}, // 参宿二 Alnitak ζ Ori
    { 83.00F,  -0.30F, 2.23F, -0.22F, 1200.0F}, // 参宿三 Mintaka δ Ori
    { 88.79F,   7.41F, 0.50F,  1.85F,  548.0F}, // 参宿四 Betelgeuse α Ori
    { 81.28F,   6.35F, 1.64F, -0.22F,  250.0F}, // 参宿五 Bellatrix γ Ori
    { 86.94F,  -9.67F, 2.09F, -0.17F,  650.0F}, // 参宿六 Saiph κ Ori
    { 78.63F,  -8.20F, 0.13F, -0.03F,  860.0F}, // 参宿七 Rigel β Ori
};
constexpr StarEdge kM20Edges[] = {
    {3, 4}, {4, 2}, {2, 0}, {0, 1}, {1, 3}, {2, 6}, {1, 5}, {6, 5}
};

// 南方朱雀 (21..27): 井 鬼 柳 星 张 翼 轸
constexpr CatalogStar kM21Jing[] = {
    { 95.74F,  22.51F, 2.88F,  1.64F,  232.0F}, // 井宿一 μ Gem
    { 97.24F,  20.21F, 4.15F, -0.12F,  540.0F}, // 井宿二 ν Gem
    { 99.43F,  16.40F, 1.93F,  0.00F,  109.0F}, // 井宿三 γ Gem
    {101.32F,  12.90F, 3.36F,  0.43F,   59.0F}, // 井宿四 ξ Gem
    {100.98F,  25.13F, 2.98F,  1.40F,  840.0F}, // 井宿五 ε Gem
    {106.03F,  20.57F, 3.79F,  0.79F, 1200.0F}, // 井宿七 ζ Gem
    {109.52F,  16.54F, 3.58F,  0.11F,  101.0F}, // 井宿八 λ Gem
};
constexpr StarEdge kM21Edges[] = {{0, 1}, {1, 2}, {2, 3}, {0, 4}, {4, 5}, {5, 6}, {6, 3}};

constexpr CatalogStar kM22Gui[] = {
    {127.90F,  18.10F, 5.33F,  1.43F,  450.0F}, // 鬼宿一 θ Cnc
    {128.18F,  20.44F, 5.33F,  1.25F,  298.0F}, // 鬼宿二 η Cnc
    {130.82F,  21.47F, 4.66F,  0.01F,  181.0F}, // 鬼宿三 γ Cnc
    {131.17F,  18.15F, 3.94F,  1.08F,  136.0F}, // 鬼宿四 δ Cnc
};
constexpr StarEdge kM22Edges[] = {{0, 1}, {1, 2}, {2, 3}, {3, 0}};

constexpr CatalogStar kM23Liu[] = {
    {129.41F,   5.70F, 4.16F,  0.00F,  160.0F}, // 柳宿一 δ Hya
    {129.74F,   3.34F, 4.44F,  1.22F,  350.0F}, // 柳宿二 σ Hya
    {130.81F,   3.40F, 4.30F, -0.20F,  586.0F}, // 柳宿三 η Hya
    {131.69F,   6.42F, 3.38F,  0.68F,  129.0F}, // 柳宿五 ε Hya
    {133.85F,   5.95F, 3.11F,  1.00F,  167.0F}, // 柳宿六 ζ Hya
    {136.04F,   5.10F, 4.99F,  1.40F,  520.0F}, // 柳宿七 ω Hya
};
constexpr StarEdge kM23Edges[] = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {3, 4}, {4, 5}};

constexpr CatalogStar kM24Xing[] = {
    {141.90F,  -8.66F, 1.98F,  1.44F,  177.0F}, // 星宿一 Alphard α Hya
    {142.47F,  -1.18F, 4.56F,  0.05F,  260.0F}, // 星宿二 τ1 Hya
    {143.00F,  -1.18F, 4.54F,  0.10F,  470.0F}, // 星宿三 τ2 Hya
    {144.96F,  -1.14F, 3.91F,  1.32F,  276.0F}, // 星宿四 ι Hya
};
constexpr StarEdge kM24Edges[] = {{0, 1}, {1, 2}, {2, 3}, {3, 0}};

constexpr CatalogStar kM25Zhang[] = {
    {147.87F, -14.85F, 4.11F, -0.07F,  259.0F}, // 张宿一 υ1 Hya
    {152.65F, -12.35F, 3.61F,  1.01F,  115.0F}, // 张宿二 λ Hya
    {156.52F, -16.84F, 3.83F,  1.46F,  234.0F}, // 张宿三 μ Hya
    {159.65F, -16.88F, 4.91F,  1.00F,  240.0F}, // 张宿五 φ Hya
    {151.14F, -13.06F, 4.60F,  0.98F,  210.0F}, // 张宿四 κ Hya
};
constexpr StarEdge kM25Edges[] = {{0, 4}, {4, 1}, {1, 2}, {2, 3}, {0, 2}};

constexpr CatalogStar kM26Yi[] = {
    {164.94F, -18.30F, 4.08F,  1.09F,  159.0F}, // 翼宿一 Alkes α Crt
    {170.50F, -17.68F, 4.08F,  0.21F,  160.0F}, // 翼宿二 γ Crt
    {169.84F, -22.83F, 4.48F,  0.03F,  340.0F}, // 翼宿七 β Crt
    {169.84F, -14.78F, 3.56F,  1.12F,  163.0F}, // 翼宿五 δ Crt
    {176.22F, -18.35F, 4.71F,  0.98F,  320.0F}, // 翼宿三 ζ Crt
    {174.16F,  -9.80F, 4.70F, -0.08F,  250.0F}, // 翼宿六 θ Crt
};
constexpr StarEdge kM26Edges[] = {{0, 2}, {2, 1}, {1, 3}, {3, 0}, {1, 4}, {3, 5}};

constexpr CatalogStar kM27Zhen[] = {
    {183.95F, -17.54F, 2.59F, -0.11F,  154.0F}, // 轸宿一 Gienah γ Crv
    {182.53F, -22.62F, 3.00F,  1.33F,  318.0F}, // 轸宿二 ε Crv
    {187.47F, -16.52F, 2.95F, -0.05F,   87.0F}, // 轸宿三 Algorab δ Crv
    {188.60F, -23.40F, 2.65F,  0.89F,  146.0F}, // 轸宿四 Kraz β Crv
};
constexpr StarEdge kM27Edges[] = {{0, 1}, {1, 3}, {3, 2}, {2, 0}};

constexpr std::array<ConstellationDef, kMansionCount> kMansionDefs = {{
    // 东方青龙 (symbol=0)
    { 0, 0, 202.5F,  -6.0F, kM00Jiao, 2, kM00Edges, 1},
    { 1, 0, 214.8F,  -8.0F, kM01Kang, 4, kM01Edges, 3},
    { 2, 0, 228.5F, -15.0F, kM02Di,   4, kM02Edges, 4},
    { 3, 0, 240.1F, -24.5F, kM03Fang, 4, kM03Edges, 3},
    { 4, 0, 247.2F, -26.7F, kM04Xin,  3, kM04Edges, 2},
    { 5, 0, 259.5F, -39.0F, kM05Wei,  9, kM05Edges, 8},
    { 6, 0, 274.3F, -32.8F, kM06Ji,   4, kM06Edges, 4},
    // 北方玄武 (symbol=1)
    { 7, 1, 281.3F, -26.2F, kM07Dou,  6, kM07Edges, 6},
    { 8, 1, 305.7F, -15.8F, kM08Niu,  6, kM08Edges, 5},
    { 9, 1, 312.5F,  -7.3F, kM09Nv,   4, kM09Edges, 4},
    {10, 1, 320.9F,  -0.2F, kM10Xu,   2, kM10Edges, 1},
    {11, 1, 330.0F,   5.2F, kM11Wei,  3, kM11Edges, 2},
    {12, 1, 346.1F,  21.6F, kM12Shi,  2, kM12Edges, 1},
    {13, 1,   2.7F,  22.1F, kM13Bi,   2, kM13Edges, 1},
    // 西方白虎 (symbol=2)
    {14, 2,  14.2F,  30.7F, kM14Kui,  7, kM14Edges, 7},
    {15, 2,  29.6F,  21.2F, kM15Lou,  3, kM15Edges, 2},
    {16, 2,  41.7F,  28.1F, kM16Wei,  3, kM16Edges, 3},
    {17, 2,  56.7F,  24.1F, kM17Mao,  5, kM17Edges, 5},
    {18, 2,  66.0F,  15.6F, kM18Bi,   6, kM18Edges, 5},
    {19, 2,  83.9F,   9.6F, kM19Zi,   3, kM19Edges, 3},
    {20, 2,  84.0F,  -1.2F, kM20Shen, 7, kM20Edges, 8},
    // 南方朱雀 (symbol=3)
    {21, 3, 101.5F,  19.2F, kM21Jing, 7, kM21Edges, 7},
    {22, 3, 129.5F,  19.5F, kM22Gui,  4, kM22Edges, 4},
    {23, 3, 132.0F,   5.0F, kM23Liu,  6, kM23Edges, 6},
    {24, 3, 143.1F,  -3.0F, kM24Xing, 4, kM24Edges, 4},
    {25, 3, 153.5F, -14.8F, kM25Zhang,5, kM25Edges, 5},
    {26, 3, 170.8F, -16.8F, kM26Yi,   6, kM26Edges, 6},
    {27, 3, 185.6F, -20.0F, kM27Zhen, 4, kM27Edges, 4},
}};

}  // namespace

const ConstellationDef& zodiacDef(int index) {
    const int wrapped = ((index % kZodiacCount) + kZodiacCount) % kZodiacCount;
    return kZodiacDefs[static_cast<std::size_t>(wrapped)];
}

const ConstellationDef& mansionDef(int index) {
    const int wrapped = ((index % kMansionCount) + kMansionCount) % kMansionCount;
    return kMansionDefs[static_cast<std::size_t>(wrapped)];
}

Vec3 raDecToUnitDir(float raDeg, float decDeg) {
    const float ra = raDeg * kDegToRad;
    const float dec = decDeg * kDegToRad;
    const float cosDec = std::cos(dec);
    return {
        cosDec * std::cos(ra),
        std::sin(dec),
        -cosDec * std::sin(ra),
    };
}

Vec3 starWorldPosition(const CatalogStar& star, float baseRadius, float depthFactor) {
    const Vec3 dir = raDecToUnitDir(star.raDeg, star.decDeg);
    // 将真实光年距离 (30..2500 ly) 通过对数映射转化为震撼的 3D 视差纵深
    const float logLy = std::log2(std::max(star.distanceLy, 20.0F));
    // log2(30) ≈ 4.9, log2(1500) ≈ 10.55 -> 归一化到 [-0.46, +0.62]
    const float normDepth = std::clamp((logLy - 7.4F) / 3.4F, -0.50F, 0.70F);
    const float radius = baseRadius * (1.0F + normDepth * 0.72F * std::clamp(depthFactor, 0.0F, 1.25F));
    return dir * radius;
}

std::array<float, 3> bvToRgb(float bv) {
    const float t = std::clamp(bv, -0.35F, 1.95F);
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    if (t < 0.0F) {
        const float k = (t + 0.35F) / 0.35F;
        r = 0.64F + 0.32F * k;
        g = 0.78F + 0.20F * k;
        b = 1.00F;
    } else if (t < 0.45F) {
        const float k = t / 0.45F;
        r = 0.96F + 0.04F * k;
        g = 0.98F - 0.02F * k;
        b = 1.00F - 0.14F * k;
    } else if (t < 1.15F) {
        const float k = (t - 0.45F) / 0.70F;
        r = 1.00F;
        g = 0.96F - 0.24F * k;
        b = 0.86F - 0.44F * k;
    } else {
        const float k = (t - 1.15F) / 0.80F;
        r = 1.00F;
        g = 0.72F - 0.30F * k;
        b = 0.42F - 0.24F * k;
    }
    return {r, g, b};
}

NebulaPalette zodiacElementPalette(int element) {
    switch (element & 3) {
        case 0: // Fire 火象：赤金日冕 + 炽橙星云
            return {
                {0.96F, 0.36F, 0.22F, 1.0F},
                {0.95F, 0.68F, 0.24F, 1.0F},
                {0.68F, 0.22F, 0.56F, 1.0F},
                {1.00F, 0.76F, 0.44F},
            };
        case 1: // Earth 土象：翡翠极光 + 暖琥珀星尘
            return {
                {0.18F, 0.68F, 0.56F, 1.0F},
                {0.84F, 0.66F, 0.32F, 1.0F},
                {0.22F, 0.46F, 0.72F, 1.0F},
                {0.58F, 0.94F, 0.76F},
            };
        case 2: // Air 风象：电光天青 + 苍穹幻紫
            return {
                {0.24F, 0.70F, 0.98F, 1.0F},
                {0.56F, 0.42F, 0.96F, 1.0F},
                {0.34F, 0.92F, 0.88F, 1.0F},
                {0.64F, 0.88F, 1.00F},
            };
        default: // Water 水象：深海琉璃蓝 + 紫罗兰星云
            return {
                {0.20F, 0.40F, 0.96F, 1.0F},
                {0.64F, 0.26F, 0.88F, 1.0F},
                {0.16F, 0.74F, 0.82F, 1.0F},
                {0.58F, 0.78F, 1.00F},
            };
    }
}

NebulaPalette fourSymbolPalette(int symbol) {
    switch (symbol & 3) {
        case 0: // 东方青龙
            return {
                {0.14F, 0.76F, 0.66F, 1.0F},
                {0.24F, 0.54F, 0.94F, 1.0F},
                {0.56F, 0.92F, 0.74F, 1.0F},
                {0.46F, 0.96F, 0.84F},
            };
        case 1: // 北方玄武
            return {
                {0.24F, 0.34F, 0.88F, 1.0F},
                {0.48F, 0.24F, 0.82F, 1.0F},
                {0.22F, 0.68F, 0.88F, 1.0F},
                {0.64F, 0.74F, 1.00F},
            };
        case 2: // 西方白虎
            return {
                {0.68F, 0.76F, 0.92F, 1.0F},
                {0.88F, 0.78F, 0.58F, 1.0F},
                {0.42F, 0.58F, 0.88F, 1.0F},
                {0.94F, 0.92F, 0.84F},
            };
        default: // 南方朱雀
            return {
                {0.96F, 0.28F, 0.28F, 1.0F},
                {0.98F, 0.64F, 0.22F, 1.0F},
                {0.78F, 0.24F, 0.58F, 1.0F},
                {1.00F, 0.68F, 0.48F},
            };
    }
}

NebulaPalette aiMoodPalette(int moodId) {
    switch (moodId) {
        case 1: // fire / passion
            return zodiacElementPalette(0);
        case 2: // calm / water
            return zodiacElementPalette(3);
        case 3: // mystic / violet
            return {
                {0.54F, 0.24F, 0.94F, 1.0F},
                {0.92F, 0.34F, 0.72F, 1.0F},
                {0.24F, 0.64F, 0.96F, 1.0F},
                {0.86F, 0.70F, 1.00F},
            };
        case 4: // gold / harmony
            return {
                {0.96F, 0.74F, 0.28F, 1.0F},
                {0.34F, 0.76F, 0.94F, 1.0F},
                {0.98F, 0.88F, 0.56F, 1.0F},
                {1.00F, 0.88F, 0.56F},
            };
        case 5: // electric / tension
            return {
                {0.96F, 0.24F, 0.48F, 1.0F},
                {0.24F, 0.82F, 0.98F, 1.0F},
                {0.82F, 0.28F, 0.96F, 1.0F},
                {1.00F, 0.54F, 0.74F},
            };
        default:
            return zodiacElementPalette(2);
    }
}

}  // namespace onebox::constellation
