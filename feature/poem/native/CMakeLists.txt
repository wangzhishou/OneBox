add_library(onebox_poem OBJECT
        PoemScene.cpp
)

target_include_directories(onebox_poem PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_poem PUBLIC onebox_engine_core)
target_compile_features(onebox_poem PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_poem)
