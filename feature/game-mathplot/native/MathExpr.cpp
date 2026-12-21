#include "MathExpr.hpp"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdlib>
#include <limits>
#include <string>
#include <vector>

namespace onebox::mathplot {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kE = 2.71828182845904523536F;
constexpr float kTau = 6.28318530717958647692F;

enum class TokenKind {
    Number,
    Ident,
    Plus,
    Minus,
    Star,
    Slash,
    Caret,
    Percent,
    LParen,
    RParen,
    Comma,
    End,
};

struct Token {
    TokenKind kind = TokenKind::End;
    float number = 0.0F;
    std::string text;
};

std::string preprocessUnicode(std::string_view input) {
    std::string out;
    out.reserve(input.size() + 16);
    for (std::size_t i = 0; i < input.size();) {
        const auto c = static_cast<unsigned char>(input[i]);
        // UTF-8 数学符号规范化
        if (c == 0xCF && i + 1 < input.size()) {
            const auto c1 = static_cast<unsigned char>(input[i + 1]);
            if (c1 == 0x80) { // π
                out += "pi";
                i += 2;
                continue;
            }
            if (c1 == 0x84) { // τ
                out += "tau";
                i += 2;
                continue;
            }
        }
        if (c == 0xCE && i + 1 < input.size()) {
            const auto c1 = static_cast<unsigned char>(input[i + 1]);
            if (c1 == 0xB8) { // θ
                out += "theta";
                i += 2;
                continue;
            }
        }
        if (c == 0xC3 && i + 1 < input.size()) {
            const auto c1 = static_cast<unsigned char>(input[i + 1]);
            if (c1 == 0x97) { // ×
                out.push_back('*');
                i += 2;
                continue;
            }
            if (c1 == 0xB7) { // ÷
                out.push_back('/');
                i += 2;
                continue;
            }
        }
        if (c == 0xC2 && i + 1 < input.size()) {
            const auto c1 = static_cast<unsigned char>(input[i + 1]);
            if (c1 == 0xB2) { // ²
                out += "^2";
                i += 2;
                continue;
            }
            if (c1 == 0xB3) { // ³
                out += "^3";
                i += 2;
                continue;
            }
            if (c1 == 0xB7) { // ·
                out.push_back('*');
                i += 2;
                continue;
            }
        }
        if (c == 0xE2 && i + 2 < input.size()) {
            const auto c1 = static_cast<unsigned char>(input[i + 1]);
            const auto c2 = static_cast<unsigned char>(input[i + 2]);
            if (c1 == 0x88 && c2 == 0x92) { // −
                out.push_back('-');
                i += 3;
                continue;
            }
            if (c1 == 0x80 && (c2 == 0x93 || c2 == 0x94)) { // – —
                out.push_back('-');
                i += 3;
                continue;
            }
            if (c1 == 0x88 && c2 == 0x9A) { // √
                out += "sqrt";
                i += 3;
                continue;
            }
        }
        out.push_back(static_cast<char>(c));
        ++i;
    }
    return out;
}

bool isFunctionName(const std::string& name) {
    static const std::array<const char*, 26> kFuncs{
        "sin", "cos", "tan", "asin", "acos", "atan", "atan2",
        "sinh", "cosh", "tanh", "exp", "ln", "log", "log10",
        "sqrt", "cbrt", "abs", "floor", "ceil", "round", "sign",
        "min", "max", "clamp", "mod", "pow",
    };
    for (const char* f : kFuncs) {
        if (name == f) return true;
    }
    return false;
}

bool tokenize(const std::string& text, std::vector<Token>& tokens, std::string* errorOut) {
    tokens.clear();
    std::size_t i = 0;
    const std::size_t n = text.size();

    while (i < n) {
        const unsigned char ch = static_cast<unsigned char>(text[i]);
        if (std::isspace(ch)) {
            ++i;
            continue;
        }
        if (std::isdigit(ch) || (ch == '.' && i + 1 < n && std::isdigit(static_cast<unsigned char>(text[i + 1])))) {
            const char* start = text.c_str() + i;
            char* endPtr = nullptr;
            const float val = std::strtof(start, &endPtr);
            if (endPtr == start) {
                if (errorOut) *errorOut = "Invalid number";
                return false;
            }
            tokens.push_back(Token{TokenKind::Number, val, {}});
            i = static_cast<std::size_t>(endPtr - text.c_str());
            continue;
        }
        if (std::isalpha(ch) || ch == '_') {
            std::string ident;
            while (i < n && (std::isalnum(static_cast<unsigned char>(text[i])) || text[i] == '_')) {
                ident.push_back(static_cast<char>(std::tolower(static_cast<unsigned char>(text[i]))));
                ++i;
            }
            tokens.push_back(Token{TokenKind::Ident, 0.0F, std::move(ident)});
            continue;
        }
        switch (text[i]) {
            case '+': tokens.push_back({TokenKind::Plus, 0.0F, {}}); break;
            case '-': tokens.push_back({TokenKind::Minus, 0.0F, {}}); break;
            case '*': tokens.push_back({TokenKind::Star, 0.0F, {}}); break;
            case '/': tokens.push_back({TokenKind::Slash, 0.0F, {}}); break;
            case '^': tokens.push_back({TokenKind::Caret, 0.0F, {}}); break;
            case '%': tokens.push_back({TokenKind::Percent, 0.0F, {}}); break;
            case '(': case '[': tokens.push_back({TokenKind::LParen, 0.0F, {}}); break;
            case ')': case ']': tokens.push_back({TokenKind::RParen, 0.0F, {}}); break;
            case ',': tokens.push_back({TokenKind::Comma, 0.0F, {}}); break;
            default:
                if (errorOut) *errorOut = std::string("Unexpected char: ") + text[i];
                return false;
        }
        ++i;
    }

    // 注入隐式乘法：如 2x、2sin(x)、(x+1)(x-1)、x(y+1)、pi*x
    std::vector<Token> expanded;
    expanded.reserve(tokens.size() + 8);
    for (std::size_t idx = 0; idx < tokens.size(); ++idx) {
        const auto& cur = tokens[idx];
        if (!expanded.empty()) {
            const auto& prev = expanded.back();
            const bool prevEndsValue = prev.kind == TokenKind::Number
                || prev.kind == TokenKind::RParen
                || (prev.kind == TokenKind::Ident && !isFunctionName(prev.text));
            const bool curStartsValue = cur.kind == TokenKind::Number
                || cur.kind == TokenKind::Ident
                || cur.kind == TokenKind::LParen;
            if (prevEndsValue && curStartsValue) {
                expanded.push_back({TokenKind::Star, 0.0F, {}});
            }
        }
        expanded.push_back(cur);
    }
    expanded.push_back({TokenKind::End, 0.0F, {}});
    tokens = std::move(expanded);
    return true;
}

class Parser {
public:
    Parser(const std::vector<Token>& tokens, std::vector<CompiledExpr::Instruction>& out, std::string* errorOut)
        : tokens_(tokens), out_(out), errorOut_(errorOut) {}

    bool parse() {
        if (!parseAddSub()) return false;
        if (peek().kind != TokenKind::End) {
            fail("Unexpected trailing token");
            return false;
        }
        return true;
    }

private:
    const Token& peek() const { return tokens_[pos_]; }
    const Token& advance() { return tokens_[pos_++]; }

    void fail(const char* msg) {
        if (errorOut_ && errorOut_->empty()) *errorOut_ = msg;
    }

    bool parseAddSub() {
        if (!parseMulDiv()) return false;
        while (peek().kind == TokenKind::Plus || peek().kind == TokenKind::Minus) {
            const TokenKind op = advance().kind;
            if (!parseMulDiv()) return false;
            out_.push_back({op == TokenKind::Plus ? CompiledExpr::Op::Add : CompiledExpr::Op::Sub, 0, 0.0F});
        }
        return true;
    }

    bool parseMulDiv() {
        if (!parseUnary()) return false;
        while (peek().kind == TokenKind::Star || peek().kind == TokenKind::Slash || peek().kind == TokenKind::Percent) {
            const TokenKind op = advance().kind;
            if (!parseUnary()) return false;
            if (op == TokenKind::Star) out_.push_back({CompiledExpr::Op::Mul, 0, 0.0F});
            else if (op == TokenKind::Slash) out_.push_back({CompiledExpr::Op::Div, 0, 0.0F});
            else out_.push_back({CompiledExpr::Op::Mod, 0, 0.0F});
        }
        return true;
    }

    bool parseUnary() {
        if (peek().kind == TokenKind::Plus) {
            advance();
            return parseUnary();
        }
        if (peek().kind == TokenKind::Minus) {
            advance();
            if (!parseUnary()) return false;
            out_.push_back({CompiledExpr::Op::Neg, 0, 0.0F});
            return true;
        }
        return parsePower();
    }

    bool parsePower() {
        if (!parsePrimary()) return false;
        if (peek().kind == TokenKind::Caret) {
            advance();
            // 右结合幂运算，支持 -x^2 = -(x^2) 且 2^-3
            if (!parseUnary()) return false;
            out_.push_back({CompiledExpr::Op::Pow, 0, 0.0F});
        }
        return true;
    }

    bool parseFunctionCall(const std::string& name) {
        if (peek().kind != TokenKind::LParen) {
            fail("Expected '(' after function");
            return false;
        }
        advance();
        int argCount = 0;
        if (peek().kind != TokenKind::RParen) {
            for (;;) {
                if (!parseAddSub()) return false;
                ++argCount;
                if (peek().kind == TokenKind::Comma) {
                    advance();
                    continue;
                }
                break;
            }
        }
        if (peek().kind != TokenKind::RParen) {
            fail("Expected ')'");
            return false;
        }
        advance();

        auto emit1 = [&](CompiledExpr::Op op) -> bool {
            if (argCount != 1) { fail("Expected 1 argument"); return false; }
            out_.push_back({op, 0, 0.0F});
            return true;
        };
        auto emit2 = [&](CompiledExpr::Op op) -> bool {
            if (argCount != 2) { fail("Expected 2 arguments"); return false; }
            out_.push_back({op, 0, 0.0F});
            return true;
        };

        if (name == "sin") return emit1(CompiledExpr::Op::Sin);
        if (name == "cos") return emit1(CompiledExpr::Op::Cos);
        if (name == "tan") return emit1(CompiledExpr::Op::Tan);
        if (name == "asin") return emit1(CompiledExpr::Op::Asin);
        if (name == "acos") return emit1(CompiledExpr::Op::Acos);
        if (name == "atan") return emit1(CompiledExpr::Op::Atan);
        if (name == "atan2") return emit2(CompiledExpr::Op::Atan2);
        if (name == "sinh") return emit1(CompiledExpr::Op::Sinh);
        if (name == "cosh") return emit1(CompiledExpr::Op::Cosh);
        if (name == "tanh") return emit1(CompiledExpr::Op::Tanh);
        if (name == "exp") return emit1(CompiledExpr::Op::Exp);
        if (name == "ln" || name == "log") return emit1(CompiledExpr::Op::Ln);
        if (name == "log10") return emit1(CompiledExpr::Op::Log10);
        if (name == "sqrt") return emit1(CompiledExpr::Op::Sqrt);
        if (name == "cbrt") return emit1(CompiledExpr::Op::Cbrt);
        if (name == "abs") return emit1(CompiledExpr::Op::Abs);
        if (name == "floor") return emit1(CompiledExpr::Op::Floor);
        if (name == "ceil") return emit1(CompiledExpr::Op::Ceil);
        if (name == "round") return emit1(CompiledExpr::Op::Round);
        if (name == "sign") return emit1(CompiledExpr::Op::Sign);
        if (name == "min") return emit2(CompiledExpr::Op::Min);
        if (name == "max") return emit2(CompiledExpr::Op::Max);
        if (name == "mod") return emit2(CompiledExpr::Op::Mod);
        if (name == "pow") return emit2(CompiledExpr::Op::Pow);
        if (name == "clamp") {
            if (argCount != 3) { fail("clamp expects 3 arguments"); return false; }
            out_.push_back({CompiledExpr::Op::Clamp, 0, 0.0F});
            return true;
        }
        fail("Unknown function");
        return false;
    }

    bool parsePrimary() {
        const Token& tok = peek();
        if (tok.kind == TokenKind::Number) {
            advance();
            out_.push_back({CompiledExpr::Op::PushConst, 0, tok.number});
            return true;
        }
        if (tok.kind == TokenKind::LParen) {
            advance();
            if (!parseAddSub()) return false;
            if (peek().kind != TokenKind::RParen) {
                fail("Unclosed parenthesis");
                return false;
            }
            advance();
            return true;
        }
        if (tok.kind == TokenKind::Ident) {
            const std::string name = tok.text;
            advance();
            if (isFunctionName(name)) {
                return parseFunctionCall(name);
            }
            if (name == "pi") { out_.push_back({CompiledExpr::Op::PushConst, 0, kPi}); return true; }
            if (name == "e") { out_.push_back({CompiledExpr::Op::PushConst, 0, kE}); return true; }
            if (name == "tau") { out_.push_back({CompiledExpr::Op::PushConst, 0, kTau}); return true; }
            if (name == "x") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::X), 0.0F}); return true; }
            if (name == "y") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::Y), 0.0F}); return true; }
            if (name == "u") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::U), 0.0F}); return true; }
            if (name == "v") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::V), 0.0F}); return true; }
            if (name == "t") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::T), 0.0F}); return true; }
            if (name == "r") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::R), 0.0F}); return true; }
            if (name == "theta" || name == "th") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::Theta), 0.0F}); return true; }
            if (name == "a") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::A), 0.0F}); return true; }
            if (name == "b") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::B), 0.0F}); return true; }
            if (name == "c") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::C), 0.0F}); return true; }
            if (name == "time") { out_.push_back({CompiledExpr::Op::PushVar, static_cast<std::uint8_t>(VarSlot::Time), 0.0F}); return true; }
            fail("Unknown identifier");
            return false;
        }
        fail("Unexpected token");
        return false;
    }

    const std::vector<Token>& tokens_;
    std::vector<CompiledExpr::Instruction>& out_;
    std::string* errorOut_;
    std::size_t pos_ = 0;
};

}  // namespace

bool CompiledExpr::compile(std::string_view input, std::string* errorOut) {
    code_.clear();
    if (errorOut) errorOut->clear();
    const std::string normalized = preprocessUnicode(input);
    std::vector<Token> tokens;
    if (!tokenize(normalized, tokens, errorOut)) {
        return false;
    }
    if (tokens.size() <= 1U) {
        if (errorOut) *errorOut = "Empty expression";
        return false;
    }
    std::vector<Instruction> bytecode;
    bytecode.reserve(tokens.size());
    Parser parser(tokens, bytecode, errorOut);
    if (!parser.parse()) {
        return false;
    }
    code_ = std::move(bytecode);
    return !code_.empty();
}

float CompiledExpr::eval(const EvalVars& vars) const noexcept {
    if (code_.empty()) return std::numeric_limits<float>::quiet_NaN();
    std::array<float, 64> stack{};
    int sp = 0;
    for (const auto& inst : code_) {
        switch (inst.op) {
            case Op::PushConst:
                if (sp >= 64) return std::numeric_limits<float>::quiet_NaN();
                stack[sp++] = inst.constant;
                break;
            case Op::PushVar:
                if (sp >= 64) return std::numeric_limits<float>::quiet_NaN();
                stack[sp++] = vars[inst.varIndex];
                break;
            case Op::Neg:
                if (sp < 1) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 1] = -stack[sp - 1];
                break;
            case Op::Add:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] += stack[sp - 1];
                --sp;
                break;
            case Op::Sub:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] -= stack[sp - 1];
                --sp;
                break;
            case Op::Mul:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] *= stack[sp - 1];
                --sp;
                break;
            case Op::Div:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] = (std::fabs(stack[sp - 1]) < 1e-8F)
                    ? std::numeric_limits<float>::quiet_NaN()
                    : (stack[sp - 2] / stack[sp - 1]);
                --sp;
                break;
            case Op::Pow:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] = std::pow(stack[sp - 2], stack[sp - 1]);
                --sp;
                break;
            case Op::Mod:
                if (sp < 2) return std::numeric_limits<float>::quiet_NaN();
                stack[sp - 2] = (std::fabs(stack[sp - 1]) < 1e-8F)
                    ? std::numeric_limits<float>::quiet_NaN()
                    : std::fmod(stack[sp - 2], stack[sp - 1]);
                --sp;
                break;
            case Op::Sin: stack[sp - 1] = std::sin(stack[sp - 1]); break;
            case Op::Cos: stack[sp - 1] = std::cos(stack[sp - 1]); break;
            case Op::Tan: stack[sp - 1] = std::tan(stack[sp - 1]); break;
            case Op::Asin: stack[sp - 1] = std::asin(stack[sp - 1]); break;
            case Op::Acos: stack[sp - 1] = std::acos(stack[sp - 1]); break;
            case Op::Atan: stack[sp - 1] = std::atan(stack[sp - 1]); break;
            case Op::Atan2:
                stack[sp - 2] = std::atan2(stack[sp - 2], stack[sp - 1]);
                --sp;
                break;
            case Op::Sinh: stack[sp - 1] = std::sinh(stack[sp - 1]); break;
            case Op::Cosh: stack[sp - 1] = std::cosh(stack[sp - 1]); break;
            case Op::Tanh: stack[sp - 1] = std::tanh(stack[sp - 1]); break;
            case Op::Exp: stack[sp - 1] = std::exp(stack[sp - 1]); break;
            case Op::Ln: stack[sp - 1] = std::log(stack[sp - 1]); break;
            case Op::Log10: stack[sp - 1] = std::log10(stack[sp - 1]); break;
            case Op::Sqrt: stack[sp - 1] = std::sqrt(stack[sp - 1]); break;
            case Op::Cbrt: stack[sp - 1] = std::cbrt(stack[sp - 1]); break;
            case Op::Abs: stack[sp - 1] = std::fabs(stack[sp - 1]); break;
            case Op::Floor: stack[sp - 1] = std::floor(stack[sp - 1]); break;
            case Op::Ceil: stack[sp - 1] = std::ceil(stack[sp - 1]); break;
            case Op::Round: stack[sp - 1] = std::round(stack[sp - 1]); break;
            case Op::Sign: {
                const float v = stack[sp - 1];
                stack[sp - 1] = (v > 0.0F) ? 1.0F : ((v < 0.0F) ? -1.0F : 0.0F);
                break;
            }
            case Op::Min:
                stack[sp - 2] = std::min(stack[sp - 2], stack[sp - 1]);
                --sp;
                break;
            case Op::Max:
                stack[sp - 2] = std::max(stack[sp - 2], stack[sp - 1]);
                --sp;
                break;
            case Op::Clamp:
                stack[sp - 3] = std::clamp(stack[sp - 3], stack[sp - 2], stack[sp - 1]);
                sp -= 2;
                break;
        }
    }
    return sp == 1 ? stack[0] : std::numeric_limits<float>::quiet_NaN();
}

}  // namespace onebox::mathplot
