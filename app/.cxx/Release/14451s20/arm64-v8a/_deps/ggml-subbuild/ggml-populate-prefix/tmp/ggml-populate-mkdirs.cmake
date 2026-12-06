# Distributed under the OSI-approved BSD 3-Clause License.  See accompanying
# file Copyright.txt or https://cmake.org/licensing for details.

cmake_minimum_required(VERSION 3.5)

file(MAKE_DIRECTORY
  "/home/ycla/install/whisper.cpp/ggml"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-build"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/tmp"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/src/ggml-populate-stamp"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/src"
  "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/src/ggml-populate-stamp"
)

set(configSubDirs )
foreach(subDir IN LISTS configSubDirs)
    file(MAKE_DIRECTORY "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/src/ggml-populate-stamp/${subDir}")
endforeach()
if(cfgdir)
  file(MAKE_DIRECTORY "/home/ycla/Dropbox/ai-projects/logibook/app/.cxx/Release/14451s20/arm64-v8a/_deps/ggml-subbuild/ggml-populate-prefix/src/ggml-populate-stamp${cfgdir}") # cfgdir has leading slash
endif()
