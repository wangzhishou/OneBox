add_library(onebox_game_mathplot OBJECT
        MathExpr.cpp
        MathPlotGame.cpp
)

target_include_directories(onebox_game_mathplot PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_game_mathplot PUBLIC onebox_engine_core)
target_compile_features(onebox_game_mathplot PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_game_mathplot)
