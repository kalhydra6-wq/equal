cmake_minimum_required(VERSION 3.22.1)

# Native Equal DSP, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
project("equal-engine")

add_library(
        equal-engine
        SHARED
        equal_engine.cpp
        equal_jni.cpp
)

find_library(log-lib log)

target_link_libraries(equal-engine ${log-lib})
