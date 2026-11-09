cmake_minimum_required(VERSION 3.22)
project(CBNative VERSION 0.1.0 LANGUAGES CXX)

add_library(cb_native SHARED
    src/cb_native.cpp
)

target_include_directories(cb_native
    PUBLIC
        ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_features(cb_native PUBLIC cxx_std_17)

target_compile_definitions(cb_native
    PRIVATE CB_NATIVE_BUILD
)

set_target_properties(cb_native PROPERTIES
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
    VERSION ${PROJECT_VERSION}
    SOVERSION 0
)
