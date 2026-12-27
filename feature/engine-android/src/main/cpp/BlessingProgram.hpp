#pragma once

#include <GLES3/gl3.h>
#include <android/log.h>
#include <cstdio>
#include <initializer_list>

namespace onebox::android::blessing {
constexpr const char* kLogTag = "OneBoxBlessingGL";

inline GLuint compileShaderParts(GLenum type, std::initializer_list<const char*> sources) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, static_cast<GLsizei>(sources.size()), sources.begin(), nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Shader compile error: %s", log);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

inline GLuint linkProgram(std::initializer_list<const char*> vertex, std::initializer_list<const char*> fragment) {
    GLuint vert = compileShaderParts(GL_VERTEX_SHADER, vertex);
    GLuint frag = compileShaderParts(GL_FRAGMENT_SHADER, fragment);
    if (!vert || !frag) {
        if (vert) glDeleteShader(vert);
        if (frag) glDeleteShader(frag);
        return 0;
    }
    GLuint program = glCreateProgram();
    glAttachShader(program, vert);
    glAttachShader(program, frag);
    glLinkProgram(program);
    glDeleteShader(vert);
    glDeleteShader(frag);
    GLint ok = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(program, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(program);
        return 0;
    }
    return program;
}

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

} // namespace onebox::android::blessing
