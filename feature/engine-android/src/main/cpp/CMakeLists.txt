cmake_minimum_required(VERSION 3.22.1)
project(onebox_engine_android LANGUAGES CXX)

get_filename_component(ONEBOX_PROJECT_ROOT "../../../../.." ABSOLUTE)
add_subdirectory("${ONEBOX_PROJECT_ROOT}/core/engine-core" "${CMAKE_BINARY_DIR}/engine-core")

# 游戏模块在 feature/game-*/native（历史上在仓库根的 game-*/native，glob 跟着搬过来）
file(GLOB ONEBOX_GAME_MANIFESTS CONFIGURE_DEPENDS "${ONEBOX_PROJECT_ROOT}/feature/game-*/native/CMakeLists.txt")
foreach(ONEBOX_GAME_MANIFEST IN LISTS ONEBOX_GAME_MANIFESTS)
    get_filename_component(ONEBOX_GAME_NATIVE_DIR "${ONEBOX_GAME_MANIFEST}" DIRECTORY)
    get_filename_component(ONEBOX_GAME_DIR "${ONEBOX_GAME_NATIVE_DIR}" DIRECTORY)
    get_filename_component(ONEBOX_GAME_NAME "${ONEBOX_GAME_DIR}" NAME)
    add_subdirectory("${ONEBOX_GAME_NATIVE_DIR}" "${CMAKE_BINARY_DIR}/${ONEBOX_GAME_NAME}")
endforeach()
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/periodic-table/native" "${CMAKE_BINARY_DIR}/periodic-table")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/constellation/native" "${CMAKE_BINARY_DIR}/constellation")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/chinese-zodiac/native" "${CMAKE_BINARY_DIR}/chinese-zodiac")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/compass/native" "${CMAKE_BINARY_DIR}/compass")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/altitude/native" "${CMAKE_BINARY_DIR}/altitude")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/iching-divination/native" "${CMAKE_BINARY_DIR}/iching-divination")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/piano/native" "${CMAKE_BINARY_DIR}/piano")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/boardgame/native" "${CMAKE_BINARY_DIR}/boardgame")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/poem/native" "${CMAKE_BINARY_DIR}/poem")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/noise-generation/native" "${CMAKE_BINARY_DIR}/noise-generation")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/webview/native" "${CMAKE_BINARY_DIR}/webview-stage")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/blessing-wall/native" "${CMAKE_BINARY_DIR}/blessing-wall")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/mystery-box/native" "${CMAKE_BINARY_DIR}/mystery-box")
add_subdirectory("${ONEBOX_PROJECT_ROOT}/feature/decision-wheel/native" "${CMAKE_BINARY_DIR}/decision-wheel")
get_property(ONEBOX_GAME_PLUGIN_TARGETS GLOBAL PROPERTY ONEBOX_GAME_PLUGIN_TARGETS)

find_package(oboe REQUIRED CONFIG)
find_package(games-frame-pacing REQUIRED CONFIG)

add_library(onebox_engine SHARED
        EngineAndroid.cpp
        GlRenderer.cpp
        GlAtmosphereRenderer.cpp
        GlCompassRenderer.cpp
        GlIChingRenderer.cpp
        GlPianoStageRenderer.cpp
        GlBoardGameRenderer.cpp
        GlTileStageRenderer.cpp
        TileStageGame.cpp
        GlPoemRenderer.cpp
        GlSurvive3DRenderer.cpp
        GlPinball3DRenderer.cpp
        GlNoiseTerrainRenderer.cpp
        GlBrowserStageRenderer.cpp
        GlBlessingRenderer.cpp
        GlBlessingFigure.cpp
        GlMysteryBoxRenderer.cpp
        GlDecisionWheelRenderer.cpp
        GlMathPlotRenderer.cpp
        GlStarfieldRenderer.cpp
        GlZodiacRenderer.cpp
        OboeAudio.cpp
)

target_include_directories(onebox_engine PRIVATE ${ONEBOX_PROJECT_ROOT})
target_compile_features(onebox_engine PRIVATE cxx_std_20)
target_link_libraries(onebox_engine PRIVATE
    onebox_engine_core
    ${ONEBOX_GAME_PLUGIN_TARGETS}
    oboe::oboe
    games-frame-pacing::swappy
    android
    log
    EGL
    GLESv3
)
target_link_options(onebox_engine PRIVATE -Wl,--build-id=none)
add_custom_command(TARGET onebox_engine POST_BUILD
    COMMAND ${CMAKE_STRIP} --remove-section .comment $<TARGET_FILE:onebox_engine>)
