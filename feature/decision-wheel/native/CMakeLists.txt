add_library(onebox_decision_wheel OBJECT
        DecisionWheelScene.cpp
)

target_include_directories(onebox_decision_wheel PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_decision_wheel PUBLIC onebox_engine_core)
target_compile_features(onebox_decision_wheel PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_decision_wheel)
