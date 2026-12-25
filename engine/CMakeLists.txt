cmake_minimum_required(VERSION 3.22)
project(ima_engine CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(IMA_BUILD_HOST "Build the desktop validation harness instead of the Android library" OFF)

set(IMA_CORE_SOURCES
    src/spec.cpp
    src/optimizer.cpp
    src/model.cpp
    src/model_train.cpp
    src/model_infer.cpp
    src/checkpoint.cpp
)

if(IMA_BUILD_HOST)
    add_executable(ima_host ${IMA_CORE_SOURCES} src/platform.cpp host/host_main.cpp)
    target_include_directories(ima_host PRIVATE include)
    target_compile_options(ima_host PRIVATE -O2)
else()
    add_library(ima_engine SHARED
        ${IMA_CORE_SOURCES}
        src/platform.cpp
        src/gpu.cpp
        src/jni.cpp
    )
    target_include_directories(ima_engine PRIVATE include)
    target_compile_options(ima_engine PRIVATE -O2 -fvisibility=hidden -ffunction-sections -fdata-sections)
    target_link_options(ima_engine PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
    target_link_libraries(ima_engine PRIVATE log dl)
endif()
