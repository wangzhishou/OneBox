add_library(onebox_iching_divination OBJECT
        IChingScene.cpp
)

target_include_directories(onebox_iching_divination PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_iching_divination PUBLIC onebox_engine_core)
target_compile_features(onebox_iching_divination PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_iching_divination)
