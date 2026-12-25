add_library(onebox_boardgame OBJECT
        BoardGame3DScene.cpp
)

target_include_directories(onebox_boardgame PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_boardgame PUBLIC onebox_engine_core)
target_compile_features(onebox_boardgame PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_boardgame)
