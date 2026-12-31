cmake_minimum_required(VERSION 3.22.1)
project(aether_llama_jni LANGUAGES C CXX)

if(NOT DEFINED LLAMA_INSTALL_DIR)
    message(FATAL_ERROR "LLAMA_INSTALL_DIR must point to the llama.cpp Android install tree")
endif()

set(LLAMA_INCLUDE_DIR "${LLAMA_INSTALL_DIR}/include")
set(LLAMA_LIB_DIR "${LLAMA_INSTALL_DIR}/lib")
foreach(required_file
    "${LLAMA_INCLUDE_DIR}/llama.h"
    "${LLAMA_LIB_DIR}/libllama.so"
    "${LLAMA_LIB_DIR}/libggml.so"
    "${LLAMA_LIB_DIR}/libggml-base.so"
    "${LLAMA_LIB_DIR}/libggml-cpu.so")
    if(NOT EXISTS "${required_file}")
        message(FATAL_ERROR "Missing llama.cpp install dependency: ${required_file}")
    endif()
endforeach()

add_library(aether_llama_jni SHARED native_llama_jni.cpp)
target_include_directories(aether_llama_jni PRIVATE "${LLAMA_INCLUDE_DIR}")
target_compile_features(aether_llama_jni PRIVATE cxx_std_17)
target_compile_options(aether_llama_jni PRIVATE -O2 -fno-exceptions)
find_library(android-log-lib log REQUIRED)
target_link_libraries(aether_llama_jni PRIVATE
    "${LLAMA_LIB_DIR}/libllama.so"
    "${LLAMA_LIB_DIR}/libggml.so"
    "${LLAMA_LIB_DIR}/libggml-base.so"
    "${LLAMA_LIB_DIR}/libggml-cpu.so"
    ${android-log-lib})
