#pragma once

#include <array>
#include <cstdint>
#include <string>
#include <string_view>
#include <vector>

namespace onebox::mathplot {

enum class VarSlot : std::uint8_t {
    X = 0,
    Y = 1,
    U = 2,
    V = 3,
    T = 4,
    R = 5,
    Theta = 6,
    A = 7,
    B = 8,
    C = 9,
    Time = 10,
    Count = 11,
};

using EvalVars = std::array<float, static_cast<std::size_t>(VarSlot::Count)>;

/**
 * 零堆分配热路径的数学表达式字节码虚拟机。
 * 支持 + - * / ^、隐式乘法、常用初等与双曲函数、常量 pi/e/tau 与变量 x,y,u,v,t,r,theta,a,b,c,time。
 */
class CompiledExpr {
public:
    enum class Op : std::uint8_t {
        PushConst,
        PushVar,
        Neg,
        Add,
        Sub,
        Mul,
        Div,
        Pow,
        Mod,
        Sin,
        Cos,
        Tan,
        Asin,
        Acos,
        Atan,
        Atan2,
        Sinh,
        Cosh,
        Tanh,
        Exp,
        Ln,
        Log10,
        Sqrt,
        Cbrt,
        Abs,
        Floor,
        Ceil,
        Round,
        Sign,
        Min,
        Max,
        Clamp,
    };

    struct Instruction {
        Op op = Op::PushConst;
        std::uint8_t varIndex = 0;
        float constant = 0.0F;
    };

    bool compile(std::string_view input, std::string* errorOut = nullptr);
    float eval(const EvalVars& vars) const noexcept;
    bool valid() const noexcept { return !code_.empty(); }
    void clear() noexcept { code_.clear(); }

private:
    std::vector<Instruction> code_;
};

}  // namespace onebox::mathplot
