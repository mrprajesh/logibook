# Install script for directory: /home/ycla/install/whisper.cpp/ggml

# Set the install prefix
if(NOT DEFINED CMAKE_INSTALL_PREFIX)
  set(CMAKE_INSTALL_PREFIX "/usr/local")
endif()
string(REGEX REPLACE "/$" "" CMAKE_INSTALL_PREFIX "${CMAKE_INSTALL_PREFIX}")

# Set the install configuration name.
if(NOT DEFINED CMAKE_INSTALL_CONFIG_NAME)
  if(BUILD_TYPE)
    string(REGEX REPLACE "^[^A-Za-z0-9_]+" ""
           CMAKE_INSTALL_CONFIG_NAME "${BUILD_TYPE}")
  else()
    set(CMAKE_INSTALL_CONFIG_NAME "Release")
  endif()
  message(STATUS "Install configuration: \"${CMAKE_INSTALL_CONFIG_NAME}\"")
endif()

# Set the component getting installed.
if(NOT CMAKE_INSTALL_COMPONENT)
  if(COMPONENT)
    message(STATUS "Install component: \"${COMPONENT}\"")
    set(CMAKE_INSTALL_COMPONENT "${COMPONENT}")
  else()
    set(CMAKE_INSTALL_COMPONENT)
  endif()
endif()

# Install shared libraries without execute permission?
if(NOT DEFINED CMAKE_INSTALL_SO_NO_EXE)
  set(CMAKE_INSTALL_SO_NO_EXE "1")
endif()

# Is this installation the result of a crosscompile?
if(NOT DEFINED CMAKE_CROSSCOMPILING)
  set(CMAKE_CROSSCOMPILING "TRUE")
endif()

# Set default install directory permissions.
if(NOT DEFINED CMAKE_OBJDUMP)
  set(CMAKE_OBJDUMP "/home/rajesh/install/android-ndk-r26c/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-objdump")
endif()

if(NOT CMAKE_INSTALL_LOCAL_ONLY)
  # Include the install script for the subdirectory.
  include("/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build/src/cmake_install.cmake")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib" TYPE STATIC_LIBRARY FILES "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build/src/libggml.a")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/include" TYPE FILE FILES
    "/home/ycla/install/whisper.cpp/ggml/include/ggml.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-cpu.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-alloc.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-backend.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-blas.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-cann.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-cpp.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-cuda.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-opt.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-metal.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-rpc.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-virtgpu.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-sycl.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-vulkan.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-webgpu.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-zendnn.h"
    "/home/ycla/install/whisper.cpp/ggml/include/ggml-openvino.h"
    "/home/ycla/install/whisper.cpp/ggml/include/gguf.h"
    )
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib" TYPE STATIC_LIBRARY FILES "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build/src/libggml-base.a")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib/cmake/ggml" TYPE FILE FILES
    "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build/ggml-config.cmake"
    "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build/ggml-config-version.cmake"
    )
endif()

