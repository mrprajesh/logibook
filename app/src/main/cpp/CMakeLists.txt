# Builds whisper.cpp (from the checkout named by whisper.dir in local.properties) plus a tiny JNI
# bridge into liblogiwhisper.so. Mirrors examples/whisper.android in that checkout.
cmake_minimum_required(VERSION 3.22)
project(logiwhisper C CXX)

set(CMAKE_CXX_STANDARD 17)
# The Android Gradle plugin leaves the Release flags empty, which built ggml at -O0 (2 s of audio
# took 30 s). Force real optimisation for every target, ggml included.
set(CMAKE_C_FLAGS_RELEASE "-O3 -DNDEBUG" CACHE STRING "" FORCE)
set(CMAKE_CXX_FLAGS_RELEASE "-O3 -DNDEBUG" CACHE STRING "" FORCE)
if(NOT WHISPER_DIR)
    message(FATAL_ERROR "WHISPER_DIR not set: add whisper.dir=/path/to/whisper.cpp to local.properties")
endif()

# moto g45 (Cortex-A76/A55) and most arm64 phones since 2018 have fp16 + dot-product.
set(ARM_FLAGS -march=armv8.2-a+fp16+dotprod)
set(GGML_CPU_ARM_ARCH armv8.2-a+fp16+dotprod CACHE STRING "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

include(FetchContent)
FetchContent_Declare(ggml SOURCE_DIR ${WHISPER_DIR}/ggml)
FetchContent_MakeAvailable(ggml)
target_compile_options(ggml PRIVATE ${ARM_FLAGS})

add_library(logiwhisper SHARED
    ${WHISPER_DIR}/src/whisper.cpp
    ${WHISPER_DIR}/src/aneforge/whisper-aneforge.cpp
    whisper_jni.cpp)

target_include_directories(logiwhisper PRIVATE
    ${WHISPER_DIR}/include ${WHISPER_DIR}/src ${WHISPER_DIR}/ggml/include)
target_compile_definitions(logiwhisper PRIVATE GGML_USE_CPU WHISPER_VERSION="logibook")
target_compile_options(logiwhisper PRIVATE ${ARM_FLAGS} -O3 -fvisibility=hidden -ffunction-sections -fdata-sections)
# 16 KB page alignment: Google Play rejects native libraries aligned to 4 KB (NDK r26 default).
target_link_options(logiwhisper PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384)

find_library(LOG_LIB log)
target_link_libraries(logiwhisper ggml ${LOG_LIB})
