cmake_minimum_required(VERSION 3.22.1)
project("scout_llama" LANGUAGES CXX)

set(JNILIB ${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI})

# The shipped arm64 build uses the prebuilt CPU library below. The emulator smoke
# test supplies its own x86_64 build, whose CPU library has the plain name.
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(GGML_CPU_LIB ggml-cpu-android_armv8.2_2)
else()
    set(GGML_CPU_LIB ggml-cpu)
endif()

add_library(scout_llama SHARED scout_llama_jni.cpp)

target_include_directories(scout_llama PRIVATE ${CMAKE_SOURCE_DIR})

target_compile_options(scout_llama PRIVATE -std=c++17 -O2)

# Required for Android 15+ and Samsung devices with 16KB page-size kernels.
# Without this the system linker rejects the .so with EINVAL at dlopen time.
target_link_options(scout_llama PRIVATE -Wl,-z,max-page-size=16384)

target_link_libraries(
        scout_llama
        -L${JNILIB}
        -lllama
        -lllama-common
        -lggml
        -lggml-base
        -l${GGML_CPU_LIB}
        android
        log
)